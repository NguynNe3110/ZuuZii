import unittest
from release_gate import check_ci, version


class ReleaseGateTest(unittest.TestCase):
    def test_flavors(self):
        self.assertEqual(version("free-v1.9.1"), ("free", "1.9.1", 1009001))
        self.assertEqual(version("premium-v1.10.0"), ("premium", "1.10.0", 1010000))

    def test_invalid_versions(self):
        for tag in ("v1.9.1", "free-v1.9", "free-v1.09.2", "premium-v1.1000.0",
                    "free-v2100.0.1", "free-v1.0.0-rc", "free-v1.2.3\n"):
            with self.subTest(tag=tag), self.assertRaises(ValueError):
                version(tag)

    def run_gate(self, *states, main="abc", branch="main", event="push"):
        results = iter(states)

        def fetch(path):
            if path == "git/ref/heads/main":
                return {"object": {"sha": main}}
            result = next(results)
            run = {"id": 1, "head_sha": "abc", "head_branch": branch, "event": event,
                   "status": "completed" if result else "in_progress", "conclusion": result}
            return {"workflow_runs": [] if result == "missing" else [run]}

        check_ci("abc", fetch, lambda seconds: None)

    def test_wait_then_success(self):
        self.run_gate(None, "success")

    def test_wrong_commit_or_ci_source(self):
        for source in ({"main": "other"}, {"branch": "dev"}, {"event": "pull_request"}):
            with self.subTest(source=source), self.assertRaises(ValueError):
                self.run_gate("success", **source)

    def test_unsuccessful_ci(self):
        for state in ("missing", "cancelled", "failure", "skipped"):
            with self.subTest(state=state), self.assertRaises(ValueError):
                self.run_gate(state)

    def test_timeout(self):
        with self.assertRaises(TimeoutError):
            self.run_gate(*([None] * 31))
