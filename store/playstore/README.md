# Play-Store-Verzeichnis

Alles hier wird beim Release mit Suffix (`v1.2.3-gt`, `v1.2.3-p`) automatisch nach Google Play übertragen
(`.github/workflows/build-apk-on-tag.yml` → `.github/scripts/play_publish.py`).

## Releases auslösen

| Tag          | Ergebnis                                                         |
|--------------|------------------------------------------------------------------|
| `v1.2.3`     | APK + AAB bauen, GitHub-Release – **kein** Play-Upload           |
| `v1.2.3-gt`  | wie oben + Upload in den Track „Geschlossener Test“ (`alpha`)    |
| `v1.2.3-p`   | wie oben + Upload in den Track „Produktion“ (`production`)       |

Voraussetzungen, sonst bricht der Workflow ab:

- `versionName` in `app/build.gradle.kts` entspricht der Tag-Version (`1.2.3`).
- Bei `-gt`/`-p`: `release_notes_1.2.3.txt` liegt in diesem Verzeichnis.

Ist der `versionCode` schon auf Play (z. B. `v1.2.3-gt` und danach `v1.2.3-p`), wird nicht neu gebaut:
Das vorhandene Bundle wird nur in den anderen Track übernommen.

## Aufbau

```
store/playstore/
├── release_notes_<version>.txt   Versionshinweise, alle Sprachen in einer Datei
└── <sprache>/                    z. B. de-DE, en-US, ja-JP (Play-Sprachcodes)
    ├── listing.json              title, short_description, full_description
    ├── icon_512.png              App-Icon 512 × 512
    ├── feature_graphic.png       Vorstellungsgrafik 1024 × 500
    ├── phone_1.png … phone_8.png Smartphone-Screenshots (Reihenfolge = Nummer)
    ├── tablet7_1.png …           optional: 7-Zoll-Tablet-Screenshots
    └── tablet10_1.png …          optional: 10-Zoll-Tablet-Screenshots
```

Ein Sprachordner wird nur berücksichtigt, wenn er eine `listing.json` enthält. Texte und Bilder werden nur
hochgeladen, wenn sie sich vom Stand auf Play unterscheiden (Vergleich per SHA-256). Fehlt eine Bildart im Ordner,
bleibt sie auf Play unverändert. Sprachordner, die es hier nicht gibt, bleiben auf Play ebenfalls unverändert.

### release_notes_&lt;version&gt;.txt

Ein Block pro Sprache, höchstens 500 Zeichen je Sprache:

```
<de-DE>
• Neu: …
</de-DE>
<en-US>
• New: …
</en-US>
```

Versionshinweise für Sprachen ohne Store-Eintrag werden übersprungen (mit Hinweis im Log).

### listing.json

```json
{
  "title": "NavXS …",
  "short_description": "höchstens 80 Zeichen",
  "full_description": "höchstens 4000 Zeichen, Zeilenumbrüche als \\n"
}
```

## Ersteinrichtung: aktuellen Store-Eintrag übernehmen

Damit der erste automatische Release nichts überschreibt, den Live-Stand von Play hierher holen:

1. GitHub → Actions → **Pull Play store listing** → *Run workflow* (läuft nur auf dem Default-Branch).
2. Artefakt `play-store-listing` herunterladen und dessen Sprachordner nach `store/playstore/` entpacken.
3. Committen. Ab dann ist dieses Verzeichnis die Quelle für den Store-Eintrag.

Der Pull-Workflow liest nur und ändert nichts auf Play.
