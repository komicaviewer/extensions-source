import subprocess
import tempfile
import unittest
from pathlib import Path

import check_release_bump


def git(root: Path, *args: str) -> None:
    subprocess.run(["git", "-C", str(root), *args], check=True, capture_output=True)


class CheckReleaseBumpTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        git(self.root, "init", "-q", "-b", "main")
        git(self.root, "config", "user.email", "t@example.com")
        git(self.root, "config", "user.name", "t")
        self.catalog = {
            "_root": str(self.root),
            "releases": [
                {"module": "ptt", "sources": [{"module": "ptt"}]},
                {"module": "komica", "sources": [{"module": "sora-komica"}]},
            ],
        }
        for module, code in (("ptt", 1), ("komica", 1)):
            self.write(f"src/{module}/build.gradle.kts", f'set("extVersionCode", {code})\n')
        self.write("src/sora-komica/src/main/A.kt", "a")
        self.write("src/ptt/src/main/P.kt", "p")
        self.commit("base")
        git(self.root, "tag", "base")

    def write(self, path: str, text: str) -> None:
        target = self.root / path
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text(text)

    def commit(self, message: str) -> None:
        git(self.root, "add", "-A")
        git(self.root, "commit", "-q", "-m", message)

    def test_source_change_without_bump_fails(self):
        self.write("src/ptt/src/main/P.kt", "changed")
        self.commit("fix")
        self.assertEqual(["ptt (versionCode 1 -> 1)"], check_release_bump.unbumped(self.catalog, "base", "HEAD"))

    def test_bump_passes(self):
        self.write("src/ptt/src/main/P.kt", "changed")
        self.write("src/ptt/build.gradle.kts", 'set("extVersionCode", 2)\n')
        self.commit("fix")
        self.assertEqual([], check_release_bump.unbumped(self.catalog, "base", "HEAD"))

    def test_sub_module_change_requires_owning_package_bump(self):
        self.write("src/sora-komica/src/main/A.kt", "changed")
        self.commit("fix")
        self.assertEqual(["komica (versionCode 1 -> 1)"], check_release_bump.unbumped(self.catalog, "base", "HEAD"))

    def test_test_only_change_needs_no_bump(self):
        self.write("src/ptt/src/test/PTest.kt", "t")
        self.commit("test")
        self.assertEqual([], check_release_bump.unbumped(self.catalog, "base", "HEAD"))

    def test_shared_change_requires_every_package(self):
        self.write("common.gradle", "x")
        self.commit("shared")
        self.assertEqual(
            ["ptt (versionCode 1 -> 1)", "komica (versionCode 1 -> 1)"],
            check_release_bump.unbumped(self.catalog, "base", "HEAD"),
        )


if __name__ == "__main__":
    unittest.main()
