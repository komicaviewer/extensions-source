"""Run the publish.yaml step scripts locally with external commands stubbed out."""
import json
import os
import re
import subprocess
import tempfile
import unittest
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
HEAD = "a" * 40
MODULES = tuple(
    release["module"]
    for release in json.loads((ROOT / "release-catalog.json").read_text(encoding="utf-8"))["releases"]
)


def steps() -> dict[str, str]:
    config = (ROOT / "cloudbuild/publish.yaml").read_text(encoding="utf-8")
    body = config.split("\nsteps:\n", 1)[1].split("\navailableSecrets:", 1)[0]
    result = {}
    for block in re.split(r"(?m)^  - id: ", body)[1:]:
        step_id = block.split("\n", 1)[0].strip()
        inline = re.search(r"(?m)^    args: \[-ceu, '(.*)'\]$", block)
        if inline:
            result[step_id] = inline.group(1)
            continue
        script = block.split("      - |\n", 1)
        assert len(script) == 2, f"{step_id} is not a bash script step"
        result[step_id] = "".join(
            line[8:] if line.startswith(" " * 8) else "\n"
            for line in script[1].splitlines(keepends=True)
        )
    return result


class PublishPipelineTest(unittest.TestCase):
    def run_step(self, step_id, *, action=None, modules=(), latest=HEAD, renew_only="false", status=0):
        """Return the python3 and git commands the step invoked."""
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.workspace = workspace = Path(temp.name)
        for name in ("source", "plan", "stubs", "secure", "sdk/build-tools/34.0.0"):
            (workspace / name).mkdir(parents=True)
        aapt = workspace / "sdk/build-tools/34.0.0/aapt"
        aapt.write_text("#!/bin/sh\n")
        aapt.chmod(0o755)
        if action is not None:
            (workspace / "plan/action").write_text(f"{action}\n")
            (workspace / "plan/modules").write_text("".join(f"{m}\n" for m in modules))
        log = workspace / "calls"
        log.touch()
        bodies = {
            command: (
                f'echo "{command} $*" >> "{log}"\n'
                f'[ "{command} $1" = "git ls-remote" ] && printf "{latest}\\trefs/heads/main\\n"\n'
            )
            for command in ("python3", "git")
        }
        # The simulation must never delete anything.
        bodies.update({command: "" for command in ("rm", "find", "shred")})
        for command, body in bodies.items():
            stub = workspace / "stubs" / command
            stub.write_text(f"#!/bin/sh\n{body}exit 0\n")
            stub.chmod(0o755)
        script = steps()[step_id].replace("$$", "$").replace("/workspace", str(workspace))
        script = re.sub(r"\$\{_[A-Z0-9_]+\}|\$BUILD_ID", "value", script)
        completed = subprocess.run(
            ["bash", "-ceu", script],
            cwd=workspace / "source",
            env={
                "PATH": f"{workspace / 'stubs'}:{os.environ['PATH']}",
                "ANDROID_SDK_ROOT": str(workspace / "sdk"),
                "SOURCE_SHA": HEAD,
                "RENEW_ONLY": renew_only,
                "REPOSITORY_URL": "source-url",
                "DISTRIBUTION_URL": "distribution-url",
                "NEWSHUB_API_SHA": HEAD,
                # Stand-ins for the secretEnv values Cloud Build injects.
                **{name: "unused" for name in (
                    "PUBLISHER_SIGNING_BUNDLE", "TUF_TARGETS_A_KEY", "TUF_TARGETS_B_KEY",
                    "TUF_SNAPSHOT_KEY", "TUF_TIMESTAMP_KEY",
                )},
            },
            capture_output=True,
            text=True,
            timeout=60,
        )
        self.assertEqual(status, completed.returncode, f"{step_id}: {completed.stderr}")
        return log.read_text().splitlines()

    def after_plan(self):
        ids = list(steps())
        return ids[ids.index("plan-release") + 1:]

    def test_nothing_runs_after_a_skip_decision(self):
        for step_id in self.after_plan():
            with self.subTest(step=step_id):
                self.assertEqual([], self.run_step(step_id, action="skip"))

    def test_plan_skips_when_main_has_moved_on(self):
        calls = self.run_step("plan-release", latest="b" * 40)
        self.assertEqual("skip\n", (self.workspace / "plan/action").read_text())
        self.assertFalse([c for c in calls if c.startswith("python3")])

    def test_plan_compares_versions_when_this_is_the_latest_commit(self):
        calls = self.run_step("plan-release")
        self.assertTrue(any("release_plan.py" in c and " plan " in c for c in calls), calls)

    def test_only_the_selected_packages_are_signed(self):
        for module in MODULES:
            with self.subTest(module=module):
                calls = self.run_step(f"sign-{module}", action="release", modules=["ptt"])
                self.assertEqual(module == "ptt", bool(calls))

    def test_each_signer_receives_well_formed_arguments(self):
        for module in MODULES:
            with self.subTest(module=module):
                (call,) = self.run_step(f"sign-{module}", action="release", modules=[module])
                tokens = call.split()
                self.assertEqual(module, tokens[tokens.index("--module") + 1])
                for flag in ("--input-dir", "--output-dir", "--apksigner", "--credentials-file"):
                    self.assertIn(flag, tokens)

    def test_stale_renewal_fails_instead_of_being_dropped(self):
        # The newer commit's build is a normal release, which would not renew.
        self.run_step("plan-release", latest="b" * 40, renew_only="true", status=1)
        self.run_step(
            "publish-exact-distribution-pr",
            action="renew", latest="b" * 40, renew_only="true", status=1,
        )

    def test_renewal_prepares_tools_without_building(self):
        calls = self.run_step("build-unsigned", action="renew")
        self.assertEqual([], calls)
        self.assertTrue((self.workspace / "android-build-tools/aapt").is_file())

    def test_renewal_signs_metadata_but_no_apk(self):
        for module in MODULES:
            self.assertEqual([], self.run_step(f"sign-{module}", action="renew"))
        for step_id in ("materialize-tuf-timestamp", "checkout-current-distribution"):
            self.assertTrue(self.run_step(step_id, action="renew"), step_id)

    def test_published_apks_complete_the_set_before_validation(self):
        script = steps()["generate-and-admit-distribution"]
        self.assertLess(script.index("release_plan.py"), script.index("validate_release_bundles.py"))

    def test_stale_build_does_not_publish(self):
        calls = self.run_step("publish-exact-distribution-pr", action="release", latest="b" * 40)
        self.assertFalse([c for c in calls if "publish_distribution_pr.py" in c])
        calls = self.run_step("publish-exact-distribution-pr", action="release")
        self.assertTrue([c for c in calls if "publish_distribution_pr.py" in c])


if __name__ == "__main__":
    unittest.main()
