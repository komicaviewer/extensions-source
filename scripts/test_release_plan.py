import hashlib
import json
import shutil
import tempfile
import unittest
from pathlib import Path

import release_plan
from release_catalog import gradle_tasks, load_catalog


ROOT = Path(__file__).resolve().parents[1]


class ReleasePlanTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.source = Path(temp.name) / "source"
        self.distribution = Path(temp.name) / "distribution"
        self.apks = Path(temp.name) / "apks"
        (self.distribution / "apk").mkdir(parents=True)
        self.catalog = {
            "_root": str(self.source),
            "releases": [
                {
                    "module": module,
                    "package": f"example.{module}",
                    "artifactName": f"newshub-{module}-v{{versionName}}.apk",
                }
                for module in ("alpha", "beta")
            ],
        }
        self.source_version("alpha", 2, "0.0.2")
        self.source_version("beta", 5, "0.0.5", prefix="bundle")
        self.market({"alpha": (2, "0.0.2"), "beta": (5, "0.0.5")})

    def source_version(self, module, code, name, prefix="ext"):
        path = self.source / "src" / module / "build.gradle.kts"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(
            f'ext {{\n    set("{prefix}VersionCode", {code})\n'
            f'    set("{prefix}VersionName", "{name}")\n}}\n',
            encoding="utf-8",
        )

    def market(self, versions):
        index = []
        for module, (code, name) in versions.items():
            apk_name = f"newshub-{module}-v{name}.apk"
            content = f"signed {module} {name}".encode()
            (self.distribution / "apk" / apk_name).write_bytes(content)
            index.append({
                "pkg": f"example.{module}",
                "versionCode": code,
                "versionName": name,
                "apkName": apk_name,
                "sha256": hashlib.sha256(content).hexdigest(),
            })
        (self.distribution / "index.json").write_text(json.dumps(index), encoding="utf-8")

    def plan(self, **options):
        return release_plan.plan(self.catalog, self.distribution, **options)

    def test_nothing_to_do_when_every_version_is_already_published(self):
        self.assertEqual(("skip", []), self.plan())

    def test_only_bumped_packages_are_released(self):
        self.source_version("beta", 6, "0.0.6", prefix="bundle")
        self.assertEqual(("release", ["beta"]), self.plan())

    def test_package_missing_from_the_market_is_released(self):
        self.market({"alpha": (2, "0.0.2")})
        self.assertEqual(("release", ["beta"]), self.plan())

    def test_version_code_downgrade_fails(self):
        self.source_version("alpha", 1, "0.0.1")
        with self.assertRaisesRegex(ValueError, "below the published"):
            self.plan()

    def test_version_name_change_without_code_bump_fails(self):
        self.source_version("alpha", 2, "0.0.3")
        with self.assertRaisesRegex(ValueError, "without a versionCode bump"):
            self.plan()

    def test_renew_only_never_builds_even_with_a_pending_bump(self):
        self.assertEqual(("renew", []), self.plan(renew_only=True))
        self.source_version("alpha", 3, "0.0.3")
        self.assertEqual(("renew", []), self.plan(renew_only=True))

    def test_fill_reuses_published_apks_for_packages_not_built(self):
        self.apks.mkdir()
        (self.apks / "newshub-beta-v0.0.6.apk").write_bytes(b"fresh")
        release_plan.fill(self.catalog, self.distribution, self.apks, ["beta"])
        self.assertEqual(
            {"newshub-alpha-v0.0.2.apk": b"signed alpha 0.0.2", "newshub-beta-v0.0.6.apk": b"fresh"},
            {path.name: path.read_bytes() for path in self.apks.iterdir()},
        )

    def test_fill_creates_the_directory_when_nothing_was_built(self):
        release_plan.fill(self.catalog, self.distribution, self.apks, [])
        self.assertEqual(2, len(list(self.apks.iterdir())))

    def test_fill_rejects_a_published_apk_that_does_not_match_its_digest(self):
        (self.distribution / "apk/newshub-alpha-v0.0.2.apk").write_bytes(b"tampered")
        with self.assertRaisesRegex(ValueError, "digest"):
            release_plan.fill(self.catalog, self.distribution, self.apks, [])

    def test_fill_fails_when_an_unbuilt_package_was_never_published(self):
        self.market({"alpha": (2, "0.0.2")})
        with self.assertRaisesRegex(ValueError, "not published"):
            release_plan.fill(self.catalog, self.distribution, self.apks, [])

    def test_every_real_release_has_readable_versions(self):
        catalog = load_catalog()
        for release in catalog["releases"]:
            code, name = release_plan.source_version(catalog, release)
            self.assertGreater(code, 0, release["module"])
            self.assertRegex(name, r"^\d+\.\d+\.\d+$")


class SelectedBuildTest(unittest.TestCase):
    def test_all_tests_run_but_only_selected_packages_are_assembled(self):
        catalog = load_catalog()
        tasks = gradle_tasks(catalog, assemble=["ptt"])
        self.assertEqual([":src:ptt:assembleRelease"], [t for t in tasks if "assemble" in t])
        self.assertEqual(
            [t for t in gradle_tasks(catalog) if "assemble" not in t],
            [t for t in tasks if "assemble" not in t],
        )


if __name__ == "__main__":
    unittest.main()
