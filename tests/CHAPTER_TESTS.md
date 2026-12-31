# Chapter tests (0.12.11)

Use synthetic data only. Compile ChapterLabelsTest.java with the pure-stub Epub (test-only) and EpubContents, ChapterLabels; run the class com.xz1.reader.ChapterLabelsTest. The anchor map script exercises the production ReaderActivity JavaScript. Use make_fixture.py to generate a small synthetic EPUB with nested anchors and an omitted spine heading, then test the real reader UI on a disposable emulator. verify_scope.py is a source-diff check for the original prepared source archive; it takes a prior 0.12.10 source ZIP and may report publication metadata differences if run against this public checkout.

The production build uses normal Android dependencies, never the test-only Epub stub. On Windows Gradle 8.9, run :app:assembleDebug offline with the original signer.
