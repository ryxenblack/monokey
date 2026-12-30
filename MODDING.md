# Monokey Modding Guide (`.mkey` / `.json`)

Monokey supports 100% offline modding via single `.json` files or portable `.mkey` (ZIP) bundles imported through **MODS → IMPORT .MKEY**.

All schemas are validated before saving with exact 1-based line and field errors. Any broken mod falls back safely to the built-in default so the IME can never crash.

---

## `.mkey` Archive Structure
```text
my_pack.mkey (ZIP)
├── manifest.json       # Pack metadata
├── layout.json         # Optional custom key layout
├── theme.json          # Optional color/surface theme
├── macros.json         # Optional multi-step macros & regex expanders
├── sounds.json         # Optional sound role mappings
├── font.ttf / font.otf # Optional custom legend font
└── sounds/             # Optional .wav or .ogg key click audio
    ├── default.wav
    ├── space.wav
    ├── backspace.wav
    └── enter.wav
```

---

## 1. `layout.json`
```json
{
  "id": "custom_dev",
  "name": "Custom Dev",
  "author": "You",
  "version": "1.0.0",
  "description": "Compact coding rows with CTRL chord.",
  "showUtilityRow": true,
  "rows": [
    [
      { "label": "CTL", "widthWeight": 1.0, "action": "CTRL" },
      { "label": "{", "output": "{", "widthWeight": 1.0 },
      { "label": "}", "output": "}", "widthWeight": 1.0 },
      { "label": "←", "widthWeight": 1.0, "action": "CURSOR_LEFT" },
      { "label": "→", "widthWeight": 1.0, "action": "CURSOR_RIGHT" }
    ],
    [
      { "label": "q", "output": "q", "longPress": "1", "widthWeight": 1.0 },
      { "label": "w", "output": "w", "longPress": "2", "widthWeight": 1.0 }
    ],
    [
      { "label": "⇧", "widthWeight": 1.5, "action": "SHIFT" },
      { "label": "⌫", "widthWeight": 1.5, "action": "BACKSPACE" }
    ],
    [
      { "label": "?123", "widthWeight": 1.4, "action": "SYMBOLS_1" },
      { "label": "MONOKEY", "output": " ", "widthWeight": 4.2, "action": "SPACE" },
      { "label": "↵", "widthWeight": 1.5, "action": "ENTER" }
    ]
  ]
}
```
Supported `action` values: `NONE`, `SHIFT`, `BACKSPACE`, `ENTER`, `SPACE`, `CTRL`, `CURSOR_LEFT`, `CURSOR_RIGHT`, `SYMBOLS_1`, `SYMBOLS_2`, `ALPHA`, `UNDO`, `REDO`, `TRACKPAD`, `SNIPPETS`, `CLIPBOARD`, `MACRO:<id>`.

---

## 2. `theme.json`
```json
{
  "id": "phosphor_amber",
  "name": "Phosphor Amber",
  "author": "You",
  "version": "1.0.0",
  "description": "Warm hardware charcoal and amber legends.",
  "bgHex": "#12100E",
  "keyBgHex": "#1B1713",
  "keyPressedHex": "#2E251A",
  "keyBorderHex": "#3A2E1E",
  "textHex": "#FFB000",
  "accentHex": "#FFB000",
  "ledHex": "#D71921",
  "keyCornerRadiusDp": 6,
  "keyBorderWidthDp": 0.75,
  "dotGridSpacingDp": 12,
  "dotGridAlpha": 0.16,
  "blurRadiusDp": 35,
  "glassAlpha": 1.0,
  "fontAsset": "DOTO"
}
```
Valid ranges: hex `#RRGGBB` or `#AARRGGBB`, `keyCornerRadiusDp` `0..24`, `keyBorderWidthDp` `0..4`, `dotGridSpacingDp` `0..32`, `dotGridAlpha` `0..1`, `blurRadiusDp` `0..120`, `glassAlpha` `0.1..1.0`.

---

## 3. `macros.json`
```json
{
  "id": "writer_macros",
  "name": "Writer Macros",
  "author": "You",
  "version": "1.0.0",
  "macros": [
    {
      "id": "md_link",
      "label": "MD LINK",
      "steps": [
        { "type": "WRAP_SELECTION", "value": "[", "suffix": "]()" },
        { "type": "MOVE_CURSOR_LEFT", "count": 1 }
      ]
    },
    {
      "id": "stamp",
      "label": "TIMESTAMP",
      "steps": [
        { "type": "INSERT_TIMESTAMP", "value": "yyyy-MM-dd HH:mm" }
      ]
    }
  ],
  "regexExpanders": [
    { "pattern": "-->$", "replacement": "→" }
  ]
}
```
Supported step types: `INSERT_TEXT`, `INSERT_TIMESTAMP`, `WRAP_SELECTION`, `MOVE_CURSOR_LEFT`, `MOVE_CURSOR_RIGHT`, `BACKSPACE`.

---

## 4. `sounds.json` (Sound Packs)
```json
{
  "id": "mechanical_thock",
  "name": "Mechanical Thock",
  "author": "You",
  "version": "1.0.0",
  "mappings": {
    "key_default": "sounds/default.wav",
    "key_space": "sounds/space.wav",
    "key_backspace": "sounds/backspace.wav",
    "key_enter": "sounds/enter.wav"
  }
}
```
Only relative paths inside the `.mkey` archive are allowed (`..` and leading `/` are rejected). Supported audio formats: `.wav` and `.ogg`.
