# Third-party components

CalcPro is built on these open-source components. Each is used unmodified, and its licence
requires the attribution below.

| Component | Used for | Licence |
|---|---|---|
| [Tesseract OCR](https://github.com/tesseract-ocr/tesseract) 5.5.0 (via the `org.bytedeco:tesseract` artifacts) | Reading problems from photos, on the device | Apache License 2.0 |
| [Leptonica](http://www.leptonica.org/) 1.85.0 (via `org.bytedeco:leptonica`) | Image processing underneath Tesseract | BSD-style (Leptonica's own licence) |
| [JavaCPP](https://github.com/bytedeco/javacpp) 1.5.11 (via `org.bytedeco:javacpp`) | Native bindings for the two libraries above | Apache License 2.0 |
| [tessdata](https://github.com/tesseract-ocr/tessdata) — `ara.traineddata`, `eng.traineddata` | Arabic and English recognition data | Apache License 2.0 |
| [Amiri](https://github.com/aliftype/amiri) | Arabic type in the exported PDF | SIL Open Font License 1.1 — `app/src/main/assets/fonts/OFL-Amiri.txt` |
| [Latin Modern](https://www.gust.org.pl/projects/e-foundry/latin-modern) | Maths type on screen and in the PDF | GUST Font License — `app/src/main/assets/fonts/GUST-FONT-LICENSE.txt` |
| [Noto Sans](https://fonts.google.com/noto/specimen/Noto+Sans) | Latin type in the exported PDF | SIL Open Font License 1.1 — `app/src/main/assets/fonts/OFL-NotoSans.txt` |
| [AndroidX Core](https://developer.android.com/jetpack/androidx) | Platform compatibility | Apache License 2.0 |

The full text of the Apache License 2.0 is at <https://www.apache.org/licenses/LICENSE-2.0>,
the SIL Open Font License 1.1 at <https://openfontlicense.org>, and the GUST Font License at
<https://www.gust.org.pl/fonts/licenses/GUST-FONT-LICENSE.txt>.

The fonts are redistributed unmodified; their licence files travel with them inside the APK.
Tesseract and Leptonica are linked as native libraries through JavaCPP, unmodified.
