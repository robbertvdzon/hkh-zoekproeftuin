const repeat = {
  "categories": [
    {
      "kind": "E",
      "initial": 51,
      "proposed": 80,
      "active": 122,
      "accepted": 71,
      "pending": 7,
      "merged": 0,
      "excluded": 2,
      "once": 68,
      "matches": 334,
      "documents": 99
    },
    {
      "kind": "G",
      "initial": 26,
      "proposed": 29,
      "active": 54,
      "accepted": 28,
      "pending": 1,
      "merged": 0,
      "excluded": 0,
      "once": 25,
      "matches": 104,
      "documents": 72
    },
    {
      "kind": "R",
      "initial": 28,
      "proposed": 15,
      "active": 41,
      "accepted": 13,
      "pending": 1,
      "merged": 1,
      "excluded": 0,
      "once": 14,
      "matches": 186,
      "documents": 93
    }
  ],
  "usage": [
    {
      "model": "gpt-6.1-terra",
      "calls": 86,
      "input": 789261,
      "output": 26073,
      "micro_usd": 919626,
      "ms": 395166
    },
    {
      "model": "gpt-6.3-astra",
      "calls": 1,
      "input": 17248,
      "output": 4617,
      "micro_usd": 322664,
      "ms": 48362
    }
  ],
  "invalid": 9,
  "elapsed": 472,
  "checks": [
    {
      "label": "Geboorte",
      "n": 9,
      "found": 9,
      "fields": 9,
      "text": 0
    },
    {
      "label": "Geschreven door",
      "n": 26,
      "found": 26,
      "fields": 26,
      "text": 0
    },
    {
      "label": "Hypotheekvestiging",
      "n": 2,
      "found": 2,
      "fields": 2,
      "text": 0
    },
    {
      "label": "Overlijden",
      "n": 14,
      "found": 14,
      "fields": 14,
      "text": 0
    },
    {
      "label": "Uitgegeven door",
      "n": 12,
      "found": 12,
      "fields": 12,
      "text": 2
    },
    {
      "label": "Verkoop",
      "n": 10,
      "found": 10,
      "fields": 10,
      "text": 1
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
      "n": 2
    },
    {
      "action": "CHECK",
      "n": 1
    },
    {
      "action": "MERGE",
      "n": 1
    },
    {
      "action": "MOVE",
      "n": 1
    },
    {
      "action": "RENAME",
      "n": 6
    },
    {
      "action": "REVIEW",
      "n": 9
    },
    {
      "action": "SKIP",
      "n": 1
    }
  ],
  "localOnly": 14,
  "coverage": {
    "alle": {
      "n": 100,
      "before": {
        "E": 99,
        "G": 49,
        "R": 57,
        "all": 34
      },
      "fields": {
        "E": 42,
        "G": 26,
        "R": 69,
        "all": 14
      },
      "text": {
        "E": 85,
        "G": 47,
        "R": 63,
        "all": 37
      },
      "combined": {
        "E": 99,
        "G": 72,
        "R": 93,
        "all": 70
      }
    },
    "archief": {
      "n": 15,
      "before": {
        "E": 15,
        "G": 13,
        "R": 6,
        "all": 6
      },
      "fields": {
        "E": 14,
        "G": 0,
        "R": 14,
        "all": 0
      },
      "text": {
        "E": 15,
        "G": 13,
        "R": 8,
        "all": 7
      },
      "combined": {
        "E": 15,
        "G": 13,
        "R": 15,
        "all": 13
      }
    },
    "artikelen": {
      "n": 15,
      "before": {
        "E": 15,
        "G": 13,
        "R": 11,
        "all": 9
      },
      "fields": {
        "E": 0,
        "G": 0,
        "R": 15,
        "all": 0
      },
      "text": {
        "E": 15,
        "G": 13,
        "R": 13,
        "all": 11
      },
      "combined": {
        "E": 15,
        "G": 13,
        "R": 15,
        "all": 13
      }
    },
    "beeldbank": {
      "n": 14,
      "before": {
        "E": 14,
        "G": 9,
        "R": 11,
        "all": 7
      },
      "fields": {
        "E": 14,
        "G": 0,
        "R": 9,
        "all": 0
      },
      "text": {
        "E": 14,
        "G": 9,
        "R": 11,
        "all": 7
      },
      "combined": {
        "E": 14,
        "G": 9,
        "R": 12,
        "all": 8
      }
    },
    "bidprent": {
      "n": 14,
      "before": {
        "E": 13,
        "G": 0,
        "R": 0,
        "all": 0
      },
      "fields": {
        "E": 14,
        "G": 14,
        "R": 14,
        "all": 14
      },
      "text": {
        "E": 0,
        "G": 0,
        "R": 0,
        "all": 0
      },
      "combined": {
        "E": 14,
        "G": 14,
        "R": 14,
        "all": 14
      }
    },
    "library": {
      "n": 14,
      "before": {
        "E": 14,
        "G": 6,
        "R": 8,
        "all": 5
      },
      "fields": {
        "E": 0,
        "G": 0,
        "R": 13,
        "all": 0
      },
      "text": {
        "E": 13,
        "G": 6,
        "R": 9,
        "all": 6
      },
      "combined": {
        "E": 13,
        "G": 6,
        "R": 14,
        "all": 6
      }
    },
    "objecten": {
      "n": 14,
      "before": {
        "E": 14,
        "G": 5,
        "R": 7,
        "all": 4
      },
      "fields": {
        "E": 0,
        "G": 0,
        "R": 4,
        "all": 0
      },
      "text": {
        "E": 14,
        "G": 5,
        "R": 10,
        "all": 5
      },
      "combined": {
        "E": 14,
        "G": 5,
        "R": 11,
        "all": 5
      }
    },
    "transcripties": {
      "n": 14,
      "before": {
        "E": 14,
        "G": 3,
        "R": 14,
        "all": 3
      },
      "fields": {
        "E": 0,
        "G": 12,
        "R": 0,
        "all": 0
      },
      "text": {
        "E": 14,
        "G": 1,
        "R": 12,
        "all": 1
      },
      "combined": {
        "E": 14,
        "G": 12,
        "R": 12,
        "all": 11
      }
    }
  },
  "channels": {
    "before": 615,
    "fieldsOnly": 158,
    "both": 19,
    "textOnly": 447,
    "combined": 624
  },
  "examples": [
    {
      "name": "Akte",
      "old": 14,
      "new": 1,
      "lost": 13,
      "gained": 0
    },
    {
      "name": "Krant",
      "old": 14,
      "new": 0,
      "lost": 14,
      "gained": 0
    },
    {
      "name": "Krantenartikel",
      "old": 14,
      "new": 0,
      "lost": 14,
      "gained": 0
    },
    {
      "name": "Organisatie",
      "old": 7,
      "new": 5,
      "lost": 4,
      "gained": 2
    },
    {
      "name": "Persoon",
      "old": 58,
      "new": 32,
      "lost": 26,
      "gained": 0
    },
    {
      "name": "Plaats",
      "old": 61,
      "new": 56,
      "lost": 9,
      "gained": 4
    }
  ],
  "retention": {
    "E": {
      "kept": 214,
      "lost": 113,
      "gained": 23
    },
    "G": {
      "kept": 30,
      "lost": 5,
      "gained": 38
    },
    "R": {
      "kept": 63,
      "lost": 20,
      "gained": 107
    }
  }
};
