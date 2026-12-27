# Calc Pro

An Android calculator: the familiar iPhone-style keypad, a proper expression parser
underneath, a scientific panel, twelve themes, animated keys, history, and a repair
engine that offers a corrected expression when the one you typed does not work.

Version 1.10.3 (versionCode 31). Package `com.youssef.calcpro`. Android 6.0 (API 23) and up,
built and tested against API 34. The signed APK is attached to the
[latest release](../../releases/latest) of this repository.

## What is in it

- **Expression parsing, not sequential entry.** Operator precedence, implicit
  multiplication (`2(3+4)`, `2π`), unary minus, nested brackets, right-associative
  powers, postfix factorial and percent. `-2^2` is -4, `2^3^2` is 512.
- **Textbook notation on screen.** The expression is drawn the way it would be written on
  paper: a division stacks as a real fraction with a bar, `^` raises what follows as a
  superscript, a root draws its radical sign and the overline over what it covers, a cube
  root carries its little 3, and `*` shows as the multiplication sign. The expression
  string underneath is unchanged, so the parser, the caret and editing all work as before.
- **Editable expression.** Tap anywhere on the expression line to drop the caret and type
  in the middle of what you have written.
- **Live preview.** The answer appears dimmed while you type and becomes the result when
  you press `=`.
- **Every answer readable, in the form you want.** A result shrinks to fit rather than
  running off the screen, and when the same answer exists in more than one form the chips
  above it switch between exact (`1/3`), decimal (`0.3333333333`) and scientific
  (`3.333333333e-1`). Exact integers print in full, even at eighteen digits. If a number
  is still wider than the screen it can be dragged sideways and starts at the least
  significant end, so nothing is ever silently cut off.
- **Scientific panel** (`fx` in the top bar): trig and inverse trig, hyperbolic, ln, log,
  log base b, log2, powers and roots, factorial, nCr, nPr, gcd, lcm, mod, round, constants
  π and e, memory keys (MC, MR, M+, M−) and a comma for two-argument functions.
  A `2nd` key swaps the panel for the inverse functions.
- **Degrees or radians** from the `DEG` chip in the top bar.
- **Graphing** from the curve icon in the top bar: its own screen with three function rows,
  each drawn in its own colour with a legend. Drag to pan, pinch to zoom, tap to drop a
  trace line that reads x and every curve's y at that point. Roots and intersections are
  found and marked with their values (`roots` and `intersections` chips), the grid picks
  its own tick step as you zoom, the vertical range fits the curves you have entered (with a
  minimum span, so a flat function still reads as a line) and refits when you change a
  function or tap reset view, and a curve is never drawn straight across an asymptote:
  the sampler breaks the line when the function is undefined or jumps most of the screen
  in one step, so `1/x` shows two branches instead of a vertical line.
- **History** from the clock icon: tap a row to insert its result, hold it to load the
  expression back for editing.
- **Error repair.** When an expression cannot be worked out the app says what is wrong and
  offers a corrected expression you can apply with one tap. It handles unbalanced brackets,
  doubled operators, an operator with nothing before or after it, a function typed without
  brackets, a function called with the wrong number of values, a misspelled function name,
  two decimal points in one number, empty brackets and stray characters. Every offered fix
  is parsed before it is shown, so the app never suggests something that does not work.
- **Read a problem from a photo.** The camera icon in the top bar offers a photo from the
  camera or from the gallery, and a photo shared into Calc Pro from any other app opens the
  same flow. The picture is read on the phone by a bundled Tesseract engine with Arabic and
  English data inside the APK, so it works with no connection and nothing is uploaded. What
  it reads is cleaned up (Arabic-Indic digits, typographic multiplication and division signs,
  a stray `=`) and placed in the expression line for you to check and edit - it is never
  evaluated for you. If nothing usable comes back the app says so plainly instead of putting
  guesswork in the field.
- **Export the problem as a PDF.** The document icon in the top bar writes a one-page A4 PDF
  and hands it to the share sheet, so it can go to WhatsApp, Drive or mail. The page carries
  the problem, the answer, any working the app has, and the graph when the problem is a graph
  problem, then the app's name and the date small at the foot. The expression and the answer
  are drawn with the same maths layout the screen uses, so a fraction is a stacked fraction
  on the page too. Arabic is drawn with an embedded Amiri face and shaped by the platform, so
  the letters join and the page runs right to left; Latin uses the embedded Noto Sans. Both
  fonts are SIL Open Font Licence, which allows embedding, and their licence files ship in
  the APK.
- **Working, not just the answer.** A calculation is worked out one rule at a time in the
  exported PDF: the brackets first, then powers and roots, then multiplication and division,
  then addition and subtraction, each with the piece being worked out and the sentence that
  says why that rule applies now. The explanation is built as structure and rendered into
  English or Arabic at the moment it is drawn, so both languages read as written rather than
  translated. It covers the order of operations over a numeric expression - fractions
  included. When an expression uses something the walker does not follow, the page shows the
  problem and the answer with no invented working rather than half a story. A sum of fractions
  is shown the way a lecturer shows it, and so is a modulo: how many whole times the divisor
  fits, what that product comes to, and what is left over. A fraction is both brought over a common denominator, the numerators
  added, then the result reduced. A root is explained by the number that produces it, and a
  power by writing the multiplication out. The page's language is chosen in Settings
  (English or العربية) and applies to the labels, the working and the numbers on the exported
  page; the app's own screens are in English.
- **Real maths typography.** The maths is set in Computer Modern, the typeface of printed
  mathematics: variables in italic serif, digits and operators upright, real superscripts,
  stacked fractions, radicals with their bar. The same face is used on the expression display,
  on the result, on the symbol keys and in the exported PDF. The fonts are Latin Modern under
  the GUST Font License, shipped unmodified with their licence file.
- **It says what is being asked.** Above the expression the app states the goal in one line:
  "Find the value of X" when a photographed problem defines a name, "Find the value of x" when
  something is unknown, and "Evaluate the expression" when it is just a calculation. The same
  line heads the exported page.
- **The photo reader refuses rather than guesses.** A read that the engine cannot make sense of,
  such as an unknown name or a jumble of letters, is reported as a failed read and the line is
  left as it was. A photographed "X = ..." keeps the name as the goal and puts the right-hand
  side in the line.
- **Twelve themes and three keypad shapes** from the contrast icon, with an animated
  colour transition.
- **Six named visual styles** from the same sheet: iOS, Liquid Glass, Android, Spotify,
  Outline and Brutal. A style is shape language, not a colour scheme: it sets corner
  radius, key fill and stroke, whether keys carry a frosted sheen, type weight, how far a
  key sinks when pressed, and the surface behind the display. Liquid Glass draws
  translucent keys over a tonal card with a highlight across the top; Brutal draws almost
  square keys in heavy type with a hairline display border; Spotify draws flat, tight,
  bold keys with its own green accent; Outline draws hollow keys. The style applies to the
  keys, the display and the graph screen together, and switching redraws with the same
  animated transition as themes. The keypad-shape chips (Round, Squircle, Square) still
  work as a coarse roundness on top of whichever style is chosen. Settings behind the sliders icon: haptics, animations, thousands
  separator, scientific keys at start, digits shown.
- **Animations that do not cost a keystroke.** Key press scale and settle, the expression
  shrinking as it grows, the result rising into place, the suggestion card sliding in,
  the scientific panel expanding.

## Opening it in Android Studio

Unzip, then File > Open and pick the `CalcPro` folder (the one containing
`settings.gradle`). Let Gradle sync. `local.properties` is created for you by Android
Studio; if you build from the command line instead, set `ANDROID_HOME` or add
`local.properties` with `sdk.dir=/path/to/Android/Sdk`.

Build with the wrapper:

```
./gradlew assembleRelease
```

The APK lands in `app/build/outputs/apk/release/app-release.apk`.

## Signing

The release key is **not** in this repository. The APK in the release was signed with a private
key that stays with its author, and it has to stay that way: an update signed with a different
key will not install over an existing copy, it will have to be uninstalled first.

To build a signed release yourself, create `keystore.properties` in the project root (it is
gitignored) pointing at your own key:

```
storeFile=../keystore.jks
storePassword=your-store-password
keyAlias=your-key-alias
keyPassword=your-key-password
```

`app/build.gradle` reads that file and signs the release variant with it. Without the file the
project still builds: the release APK comes out unsigned and the debug variant uses the standard
debug key. See `keystore.properties.example`.

## Third-party components

Tesseract, Leptonica, the Arabic and English traineddata, and the three bundled fonts each carry
their own licence. `THIRD-PARTY-NOTICES.md` lists them with links and the licence files that ship
inside the app.

## Layout

```
app/src/main/java/com/youssef/calcpro/
  Parser.java        lexer, recursive-descent parser, evaluator, exact values
  Val.java           a number: double plus optional exact fraction or symbolic form
  Engine.java        the one entry point the UI uses
  Repair.java        finds what is wrong and proposes a corrected expression
  Fmt.java           display formatting
  MainActivity.java  the screen, key handling, evaluation, history
  DisplayView.java   expression, caret, result and its arrival animation
  KeyButton.java     one key, drawn to fit the theme and shape
  Theme.java         the twelve palettes
  Style.java         the six named shape styles
  Sheets.java        history, theme and settings sheets
  Prefs.java         everything remembered between launches
  Ui.java, Toggle.java, IconView.java   small view helpers
```

## Not in this build yet

Programmer mode (hex/dec/oct/bin), unit conversion, a live camera overlay and handwriting
recognition are the next increments. Nothing in the UI pretends they
exist.
