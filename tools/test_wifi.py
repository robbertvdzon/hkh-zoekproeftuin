import unittest
from wifi import destination, local_links


class WifiTest(unittest.TestCase):
    def test_routes(self):
        self.assertEqual(8600, destination("GET", "/collecties.html"))
        self.assertEqual(8598, destination("GET", "/api/management"))
        self.assertEqual(8599, destination("POST", "/api/search"))
        self.assertEqual(8599, destination("POST", "/api/search/stream"))
        self.assertEqual(8598, destination("POST", "/api/management/lab/test"))

    def test_no_changes(self):
        for path in ["/api/trial/graph/rebuild", "/api/management/lab/restore",
                     "/api/management/documents/1/advice", "/api/trial/import", "//example.org"]:
            self.assertIsNone(destination("POST", path))
        self.assertIsNone(destination("GET", "/../etc"))

    def test_no_rewrite_of_archive_text(self):
        data = b"http://127.0.0.1:8599/api/search"
        self.assertEqual(data, local_links("/api/inspection/data", data))
        self.assertEqual(b"/api/search", local_links("/publiek/config.js", data))


if __name__ == "__main__":
    unittest.main()
