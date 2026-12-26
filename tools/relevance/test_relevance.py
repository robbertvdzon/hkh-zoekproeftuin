import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import batch
import judge


class SelectionTest(unittest.TestCase):
    def test_invalid_source_is_rejected(self):
        with patch('batch.ask', return_value={'answer': {'direct': [0], 'context': []}}):
            with self.assertRaises(ValueError):
                batch.select('vraag', [{}], None)

    def test_reverse_maps_positions_back_to_documents(self):
        hits = [{'documentId': n} for n in range(20, 32)]
        documents = {str(n): dict(title='Titel', summary='Tekst') for n in range(20, 32)}
        rows = [dict(question='Vraag', rankings=[dict(hits=hits)])]
        result = dict(answer=dict(direct=[1, 1], context=[1, 10]))
        with tempfile.TemporaryDirectory() as folder, patch('batch.select', return_value=result):
            batch.compare(rows, documents, Path(folder), reverse=True)
            record = json.loads((Path(folder)/'results.json').read_text())[0]
            self.assertEqual([29], record['direct'])
            self.assertEqual([20], record['context'])

    def test_invalid_label_is_rejected(self):
        with patch('judge.ask', return_value={'answer': {'label': 'onbekend'}}):
            with self.assertRaises(ValueError):
                judge.classify('vraag', 'tekst', None)


if __name__ == '__main__':
    unittest.main()
