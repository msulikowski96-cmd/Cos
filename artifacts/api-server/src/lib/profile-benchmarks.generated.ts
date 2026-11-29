// Plik generowany przez scripts/calibrate-profile.ts — nie edytuj ręcznie.
// Źródło: prawdziwe mecze rankingowe z API Riot Games (patrz meta). Same agregaty i współczynniki, bez danych graczy.
export const BENCH_META = {
 "generatedAt": "2026-11-29",
 "region": "EUW",
 "queue": "Solo/Duo",
 "matches": 289,
 "participants": 2890,
 "matchesByGroup": {
  "BRONZE": 24,
  "SILVER": 22,
  "GOLD": 33,
  "PLATINUM": 42,
  "EMERALD": 28,
  "DIAMOND": 50,
  "MASTER_PLUS": 90
 }
} as const;

/** Cel roli = górna ćwiartka graczy tej roli (przy śmierciach i czasie martwym: najlepsza ćwiartka). W silniku to 80 pkt za metrykę. */
export const ROLE_TARGETS = {
 "TOP": {
  "kda": 3,
  "csPerMin": 7.67,
  "damagePerMin": 1023,
  "damageShare": 26.25,
  "killParticipation": 44.13,
  "visionPerMin": 0.92,
  "goldPerMin": 454,
  "deathsPer10": 1.47,
  "wardScorePer10": 4.9,
  "objectiveActions": 3,
  "lanePressure": 38.87,
  "assistsPer10": 2.42,
  "soloImpact": 4,
  "timeDeadPct": 8.07
 },
 "JUNGLE": {
  "kda": 4.77,
  "csPerMin": 7.52,
  "damagePerMin": 905,
  "damageShare": 23.19,
  "killParticipation": 58.79,
  "visionPerMin": 1.06,
  "goldPerMin": 497,
  "deathsPer10": 1.16,
  "wardScorePer10": 5.68,
  "objectiveActions": 2,
  "lanePressure": 32.39,
  "assistsPer10": 3.44,
  "soloImpact": 2.4,
  "timeDeadPct": 5.78
 },
 "MIDDLE": {
  "kda": 4,
  "csPerMin": 7.73,
  "damagePerMin": 1084,
  "damageShare": 27.34,
  "killParticipation": 54.17,
  "visionPerMin": 0.88,
  "goldPerMin": 466,
  "deathsPer10": 1.39,
  "wardScorePer10": 5.55,
  "objectiveActions": 2.41,
  "lanePressure": 34.2,
  "assistsPer10": 2.95,
  "soloImpact": 4,
  "timeDeadPct": 7.3
 },
 "BOTTOM": {
  "kda": 3.6,
  "csPerMin": 8.06,
  "damagePerMin": 1107,
  "damageShare": 27.67,
  "killParticipation": 56.97,
  "visionPerMin": 0.81,
  "goldPerMin": 535,
  "deathsPer10": 1.57,
  "wardScorePer10": 5.3,
  "objectiveActions": 3,
  "lanePressure": 26.55,
  "assistsPer10": 3.24,
  "soloImpact": 2.05,
  "timeDeadPct": 7.53
 },
 "UTILITY": {
  "kda": 4.33,
  "csPerMin": 1.53,
  "damagePerMin": 561,
  "damageShare": 15.38,
  "killParticipation": 63.99,
  "visionPerMin": 2.87,
  "goldPerMin": 350,
  "deathsPer10": 1.45,
  "wardScorePer10": 18.83,
  "objectiveActions": 1,
  "lanePressure": 15.75,
  "assistsPer10": 6.63,
  "soloImpact": 0.35,
  "timeDeadPct": 5.8
 }
} as const;

/** Cel dla trafień skillshotów (trafione / trafione+uniknięte, %): górna ćwiartka. */
export const SKILLSHOT_TARGET = 70.49;

/** Średnia z meczów dla roli i rangi (trend-linia przez rangi). Z tym porównujemy średnią gracza. */
export const TIER_MEANS = {
 "TOP": {
  "BRONZE": {
   "kda": 2.67,
   "csPerMin": 6.11,
   "visionPerMin": 0.76,
   "damagePerMin": 877,
   "killParticipation": 36.5,
   "deathsPer10": 2.33
  },
  "SILVER": {
   "kda": 2.65,
   "csPerMin": 6.34,
   "visionPerMin": 0.76,
   "damagePerMin": 859,
   "killParticipation": 35.9,
   "deathsPer10": 2.28
  },
  "GOLD": {
   "kda": 2.63,
   "csPerMin": 6.56,
   "visionPerMin": 0.77,
   "damagePerMin": 842,
   "killParticipation": 35.4,
   "deathsPer10": 2.23
  },
  "PLATINUM": {
   "kda": 2.61,
   "csPerMin": 6.79,
   "visionPerMin": 0.78,
   "damagePerMin": 824,
   "killParticipation": 34.8,
   "deathsPer10": 2.18
  },
  "EMERALD": {
   "kda": 2.59,
   "csPerMin": 7.02,
   "visionPerMin": 0.79,
   "damagePerMin": 806,
   "killParticipation": 34.3,
   "deathsPer10": 2.13
  },
  "DIAMOND": {
   "kda": 2.57,
   "csPerMin": 7.25,
   "visionPerMin": 0.8,
   "damagePerMin": 789,
   "killParticipation": 33.7,
   "deathsPer10": 2.09
  },
  "MASTER_PLUS": {
   "kda": 2.55,
   "csPerMin": 7.48,
   "visionPerMin": 0.81,
   "damagePerMin": 771,
   "killParticipation": 33.2,
   "deathsPer10": 2.04
  }
 },
 "JUNGLE": {
  "BRONZE": {
   "kda": 3.41,
   "csPerMin": 6.29,
   "visionPerMin": 0.85,
   "damagePerMin": 732,
   "killParticipation": 45.2,
   "deathsPer10": 1.99
  },
  "SILVER": {
   "kda": 3.65,
   "csPerMin": 6.46,
   "visionPerMin": 0.86,
   "damagePerMin": 731,
   "killParticipation": 46.3,
   "deathsPer10": 1.98
  },
  "GOLD": {
   "kda": 3.88,
   "csPerMin": 6.63,
   "visionPerMin": 0.88,
   "damagePerMin": 729,
   "killParticipation": 47.4,
   "deathsPer10": 1.96
  },
  "PLATINUM": {
   "kda": 4.12,
   "csPerMin": 6.79,
   "visionPerMin": 0.89,
   "damagePerMin": 728,
   "killParticipation": 48.6,
   "deathsPer10": 1.94
  },
  "EMERALD": {
   "kda": 4.36,
   "csPerMin": 6.96,
   "visionPerMin": 0.91,
   "damagePerMin": 726,
   "killParticipation": 49.7,
   "deathsPer10": 1.92
  },
  "DIAMOND": {
   "kda": 4.59,
   "csPerMin": 7.13,
   "visionPerMin": 0.92,
   "damagePerMin": 725,
   "killParticipation": 50.8,
   "deathsPer10": 1.91
  },
  "MASTER_PLUS": {
   "kda": 4.83,
   "csPerMin": 7.29,
   "visionPerMin": 0.94,
   "damagePerMin": 723,
   "killParticipation": 51.9,
   "deathsPer10": 1.89
  }
 },
 "MIDDLE": {
  "BRONZE": {
   "kda": 3.4,
   "csPerMin": 6.08,
   "visionPerMin": 0.71,
   "damagePerMin": 911,
   "killParticipation": 42.4,
   "deathsPer10": 2.23
  },
  "SILVER": {
   "kda": 3.38,
   "csPerMin": 6.34,
   "visionPerMin": 0.72,
   "damagePerMin": 900,
   "killParticipation": 42.8,
   "deathsPer10": 2.2
  },
  "GOLD": {
   "kda": 3.36,
   "csPerMin": 6.59,
   "visionPerMin": 0.72,
   "damagePerMin": 889,
   "killParticipation": 43.2,
   "deathsPer10": 2.16
  },
  "PLATINUM": {
   "kda": 3.34,
   "csPerMin": 6.85,
   "visionPerMin": 0.72,
   "damagePerMin": 878,
   "killParticipation": 43.5,
   "deathsPer10": 2.13
  },
  "EMERALD": {
   "kda": 3.32,
   "csPerMin": 7.11,
   "visionPerMin": 0.72,
   "damagePerMin": 867,
   "killParticipation": 43.9,
   "deathsPer10": 2.1
  },
  "DIAMOND": {
   "kda": 3.3,
   "csPerMin": 7.37,
   "visionPerMin": 0.72,
   "damagePerMin": 855,
   "killParticipation": 44.2,
   "deathsPer10": 2.06
  },
  "MASTER_PLUS": {
   "kda": 3.28,
   "csPerMin": 7.63,
   "visionPerMin": 0.72,
   "damagePerMin": 844,
   "killParticipation": 44.6,
   "deathsPer10": 2.03
  }
 },
 "BOTTOM": {
  "BRONZE": {
   "kda": 2.87,
   "csPerMin": 6.26,
   "visionPerMin": 0.66,
   "damagePerMin": 857,
   "killParticipation": 45.1,
   "deathsPer10": 2.37
  },
  "SILVER": {
   "kda": 2.98,
   "csPerMin": 6.56,
   "visionPerMin": 0.66,
   "damagePerMin": 864,
   "killParticipation": 45.6,
   "deathsPer10": 2.36
  },
  "GOLD": {
   "kda": 3.09,
   "csPerMin": 6.87,
   "visionPerMin": 0.66,
   "damagePerMin": 872,
   "killParticipation": 46.1,
   "deathsPer10": 2.35
  },
  "PLATINUM": {
   "kda": 3.2,
   "csPerMin": 7.17,
   "visionPerMin": 0.66,
   "damagePerMin": 879,
   "killParticipation": 46.6,
   "deathsPer10": 2.34
  },
  "EMERALD": {
   "kda": 3.31,
   "csPerMin": 7.48,
   "visionPerMin": 0.66,
   "damagePerMin": 887,
   "killParticipation": 47.1,
   "deathsPer10": 2.33
  },
  "DIAMOND": {
   "kda": 3.42,
   "csPerMin": 7.78,
   "visionPerMin": 0.67,
   "damagePerMin": 895,
   "killParticipation": 47.6,
   "deathsPer10": 2.32
  },
  "MASTER_PLUS": {
   "kda": 3.53,
   "csPerMin": 8.09,
   "visionPerMin": 0.67,
   "damagePerMin": 902,
   "killParticipation": 48.1,
   "deathsPer10": 2.31
  }
 },
 "UTILITY": {
  "BRONZE": {
   "kda": 4.01,
   "csPerMin": 1.42,
   "visionPerMin": 1.98,
   "damagePerMin": 518,
   "killParticipation": 51.3,
   "deathsPer10": 2.18
  },
  "SILVER": {
   "kda": 4.06,
   "csPerMin": 1.36,
   "visionPerMin": 2.11,
   "damagePerMin": 495,
   "killParticipation": 52.3,
   "deathsPer10": 2.18
  },
  "GOLD": {
   "kda": 4.12,
   "csPerMin": 1.31,
   "visionPerMin": 2.24,
   "damagePerMin": 471,
   "killParticipation": 53.3,
   "deathsPer10": 2.18
  },
  "PLATINUM": {
   "kda": 4.18,
   "csPerMin": 1.26,
   "visionPerMin": 2.37,
   "damagePerMin": 448,
   "killParticipation": 54.3,
   "deathsPer10": 2.18
  },
  "EMERALD": {
   "kda": 4.23,
   "csPerMin": 1.2,
   "visionPerMin": 2.51,
   "damagePerMin": 425,
   "killParticipation": 55.3,
   "deathsPer10": 2.18
  },
  "DIAMOND": {
   "kda": 4.29,
   "csPerMin": 1.15,
   "visionPerMin": 2.64,
   "damagePerMin": 401,
   "killParticipation": 56.4,
   "deathsPer10": 2.18
  },
  "MASTER_PLUS": {
   "kda": 4.34,
   "csPerMin": 1.09,
   "visionPerMin": 2.77,
   "damagePerMin": 378,
   "killParticipation": 57.4,
   "deathsPer10": 2.18
  }
 }
} as const;

/**
 * Model szacowania rangi: regresja grzbietowa na cechach gry, osobno dla roli. "accuracy" to wynik na meczach,
 * których model nie widział przy uczeniu (profil z 20 gier wylosowanych z danej rangi i roli).
 */
export const RANK_MODEL = {
 "features": [
  "csPerMin",
  "visionPerMin",
  "controlWards",
  "logKda",
  "deathsPer10",
  "killParticipation",
  "damageShare",
  "goldPerMin",
  "wardScorePer10",
  "damagePerMin"
 ],
 "roles": {
  "TOP": {
   "mu": [
    6.792,
    0.78215,
    0.45529,
    1.0731,
    2.18407,
    34.81364,
    22.1022,
    406.62325,
    4.18234,
    824.02178
   ],
   "sd": [
    1.33948,
    0.26094,
    1.02113,
    0.58901,
    1.06364,
    14.24058,
    7.00171,
    69.23196,
    1.59631,
    321.76457
   ],
   "coef": [
    0.9639,
    -0.51841,
    -0.42911,
    0.00543,
    0.03754,
    0.19006,
    -0.27192,
    -0.38349,
    0.90457,
    0.03823
   ],
   "intercept": 4,
   "lambda": 3,
   "gameR2": 0.134
  },
  "JUNGLE": {
   "mu": [
    6.79434,
    0.89335,
    1.00155,
    1.39476,
    1.94233,
    48.55715,
    19.2669,
    451.44292,
    4.51597,
    727.70729
   ],
   "sd": [
    1.19933,
    0.31103,
    1.48921,
    0.64527,
    1.01599,
    14.86172,
    6.53121,
    74.69836,
    2.22402,
    313.37649
   ],
   "coef": [
    0.75305,
    -0.03027,
    0.15509,
    -0.0746,
    0.31558,
    0.53667,
    -0.22621,
    0.06706,
    0.17573,
    -0.24528
   ],
   "intercept": 4,
   "lambda": 30,
   "gameR2": 0.14
  },
  "MIDDLE": {
   "mu": [
    6.85232,
    0.71823,
    0.67807,
    1.25061,
    2.13029,
    43.50443,
    23.36666,
    420.5603,
    4.51634,
    877.66291
   ],
   "sd": [
    1.30466,
    0.27738,
    1.16644,
    0.6181,
    1.0857,
    14.97177,
    6.5403,
    75.18365,
    1.89843,
    329.26578
   ],
   "coef": [
    0.92879,
    -0.25178,
    -0.03395,
    -0.16209,
    0.18899,
    0.39943,
    -0.18981,
    0.03489,
    0.36223,
    -0.21895
   ],
   "intercept": 4,
   "lambda": 30,
   "gameR2": 0.186
  },
  "BOTTOM": {
   "mu": [
    7.17331,
    0.66463,
    0.4606,
    1.22216,
    2.34046,
    46.58398,
    23.31794,
    475.18001,
    4.46015,
    879.40721
   ],
   "sd": [
    1.33144,
    0.26841,
    1.09711,
    0.59867,
    1.08716,
    14.73268,
    8.03557,
    96.33059,
    2.03967,
    383.47662
   ],
   "coef": [
    1.08615,
    -0.81389,
    -0.39285,
    0.10673,
    0.47677,
    0.08029,
    0.01614,
    -0.08818,
    1.22419,
    -0.24971
   ],
   "intercept": 4,
   "lambda": 3,
   "gameR2": 0.292
  },
  "UTILITY": {
   "mu": [
    1.2562,
    2.37271,
    3.9013,
    1.39782,
    2.17965,
    54.32508,
    11.9463,
    317.67512,
    15.21001,
    447.84041
   ],
   "sd": [
    0.64768,
    0.694,
    3.62002,
    0.642,
    1.05598,
    13.25936,
    5.5753,
    49.40165,
    5.84521,
    246.38536
   ],
   "coef": [
    -0.26908,
    -0.37868,
    -0.87231,
    -0.07598,
    0.04282,
    0.14506,
    0.4098,
    0.14866,
    1.97809,
    -0.60387
   ],
   "intercept": 4,
   "lambda": 3,
   "gameR2": 0.284
  }
 },
 "cuts": [
  [
   4.537,
   "MASTER"
  ],
  [
   4.27,
   "DIAMOND"
  ],
  [
   4.117,
   "EMERALD"
  ],
  [
   3.952,
   "PLATINUM"
  ],
  [
   3.751,
   "GOLD"
  ],
  [
   3.44,
   "SILVER"
  ],
  [
   3.078,
   "BRONZE"
  ],
  [
   -99,
   "IRON"
  ]
 ],
 "accuracy": {
  "exactPct": 41,
  "within1Pct": 85,
  "mae": 0.77,
  "trivialMae": 1.71,
  "games": 20
 }
} as const;
