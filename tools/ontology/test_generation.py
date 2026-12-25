"""Vergelijk de opdrachten zonder sleutels of netwerkverkeer."""
import json
import unittest
from unittest.mock import patch

import generation
import run


class GenerationTest(unittest.TestCase):
    def test_same_input_and_supported_effort(self):
        rows = [('1','Fictief museum')]
        baseline = json.loads(run.payload('gpt','archief-1',rows))
        with patch.object(run,'MODELS',generation.MODELS):
            for alias in generation.MODELS:
                body = json.loads(run.payload(alias,'archief-1',rows))
                self.assertEqual(body['messages'],baseline['messages'])
                self.assertEqual(body['reasoning_effort'],'low' if alias=='sol' else 'none')
                self.assertFalse(body['store'])

    def test_cost_for_one_million_tokens_in_each_direction(self):
        usage = dict(prompt_tokens=1000000,completion_tokens=1000000)
        with patch.object(run,'MODELS',generation.MODELS):
            for alias,expected in [('sol',12),('terra',6),('luna',.6)]:
                self.assertAlmostEqual(run.charge(alias,dict(usage=usage)),expected)
