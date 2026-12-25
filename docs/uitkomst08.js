const outcome = {
  "state": "DONE",
  "processed": 100,
  "categories": [
    {
      "kind": "E",
      "initial": 51,
      "proposed": 87,
      "active": 122,
      "accepted": 71,
      "pending": 5,
      "merged": 0,
      "excluded": 11,
      "once": 75,
      "matches": 443,
      "documents": 99
    },
    {
      "kind": "G",
      "initial": 26,
      "proposed": 26,
      "active": 51,
      "accepted": 25,
      "pending": 1,
      "merged": 0,
      "excluded": 0,
      "once": 21,
      "matches": 68,
      "documents": 49
    },
    {
      "kind": "R",
      "initial": 28,
      "proposed": 18,
      "active": 41,
      "accepted": 13,
      "pending": 0,
      "merged": 4,
      "excluded": 1,
      "once": 15,
      "matches": 104,
      "documents": 57
    }
  ],
  "collections": [
    {
      "collection": "archief",
      "n": 15,
      "e": 15,
      "g": 13,
      "r": 6,
      "all_three": 6
    },
    {
      "collection": "artikelen",
      "n": 15,
      "e": 15,
      "g": 13,
      "r": 11,
      "all_three": 9
    },
    {
      "collection": "beeldbank",
      "n": 14,
      "e": 14,
      "g": 9,
      "r": 11,
      "all_three": 7
    },
    {
      "collection": "bidprent",
      "n": 14,
      "e": 13,
      "g": 0,
      "r": 0,
      "all_three": 0
    },
    {
      "collection": "library",
      "n": 14,
      "e": 14,
      "g": 6,
      "r": 8,
      "all_three": 5
    },
    {
      "collection": "objecten",
      "n": 14,
      "e": 14,
      "g": 5,
      "r": 7,
      "all_three": 4
    },
    {
      "collection": "transcripties",
      "n": 14,
      "e": 14,
      "g": 3,
      "r": 14,
      "all_three": 3
    }
  ],
  "growth": [
    {
      "n": 0,
      "e": 51,
      "g": 26,
      "r": 28
    },
    {
      "n": 10,
      "e": 60,
      "g": 29,
      "r": 29
    },
    {
      "n": 20,
      "e": 70,
      "g": 30,
      "r": 30
    },
    {
      "n": 30,
      "e": 82,
      "g": 36,
      "r": 32
    },
    {
      "n": 40,
      "e": 90,
      "g": 38,
      "r": 32
    },
    {
      "n": 50,
      "e": 107,
      "g": 40,
      "r": 34
    },
    {
      "n": 60,
      "e": 113,
      "g": 41,
      "r": 35
    },
    {
      "n": 70,
      "e": 120,
      "g": 42,
      "r": 39
    },
    {
      "n": 80,
      "e": 128,
      "g": 45,
      "r": 40
    },
    {
      "n": 90,
      "e": 131,
      "g": 48,
      "r": 45
    },
    {
      "n": 100,
      "e": 138,
      "g": 52,
      "r": 46
    }
  ],
  "usage": [
    {
      "model": "gpt-6.1-terra",
      "calls": 100,
      "input": 930059,
      "output": 30953,
      "micro_usd": 1084824,
      "ms": 470238
    },
    {
      "model": "gpt-6.3-astra",
      "calls": 1,
      "input": 17667,
      "output": 4724,
      "micro_usd": 330296,
      "ms": 50295
    }
  ],
  "checks": [
    {
      "label": "Geboorte",
      "n": 9,
      "found": 0
    },
    {
      "label": "Geschreven door",
      "n": 26,
      "found": 0
    },
    {
      "label": "Hypotheekvestiging",
      "n": 2,
      "found": 0
    },
    {
      "label": "Overlijden",
      "n": 14,
      "found": 0
    },
    {
      "label": "Uitgegeven door",
      "n": 12,
      "found": 2
    },
    {
      "label": "Verkoop",
      "n": 10,
      "found": 0
    }
  ],
  "actions": [
    {
      "action": "ACCEPT",
      "n": 105
    },
    {
      "action": "ALIAS",
      "n": 11
    },
    {
      "action": "ATTRIBUTE",
      "n": 12
    },
    {
      "action": "CHECK",
      "n": 1
    },
    {
      "action": "MERGE",
      "n": 4
    },
    {
      "action": "MOVE",
      "n": 2
    },
    {
      "action": "RENAME",
      "n": 2
    },
    {
      "action": "REVIEW",
      "n": 6
    }
  ],
  "invalid": 7,
  "proposedAliases": 12,
  "reversed": 8,
  "records": 19985,
  "estimateUsd": 219.71,
  "estimateHours": 28.53,
  "elapsed": 563
};
