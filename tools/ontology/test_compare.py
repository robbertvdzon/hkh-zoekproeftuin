"""Controleer de toewijzing zonder netwerk of archiefbestanden."""
import json
import unittest
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

import compare


class ProposalTest(unittest.TestCase):
    def parse(self, text):
        answer = {'content': [{'type': 'text', 'text': text}]}
        with TemporaryDirectory() as folder, patch.object(compare, 'OUT', Path(folder)):
            (Path(folder)/'opus-R.json').write_text(json.dumps({'answer': answer}))
            return compare.read('opus', 'R', 3)

    def test_preserves_direction_duplicates_and_gaps(self):
        rows = self.parse('R|familie|ouder_van|1,-2|familieband\n?|familie|kind|2|onduidelijk')
        self.assertFalse(rows[1][0][3])
        self.assertTrue(rows[2][0][3])
        self.assertEqual(len(rows[2]), 2)
        self.assertEqual(rows[3], [])

    def test_rejects_unknown_index(self):
        with self.assertRaises(ValueError):
            self.parse('R|familie|ouder_van|4|familieband')
