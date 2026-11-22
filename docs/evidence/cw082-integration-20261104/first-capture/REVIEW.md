# Source834 first capture correction

Base inspected: reception-guard 6ba1387b17f7b9b6ee4d760cf10dad8eef8f64c1, fixture inherited unchanged from physical source834.

Physical observations supplied by root: first request1088ms, first visible1551ms/callback1559ms, duration10008ms, reported camera_restore_read_ms18 (writer initialization opens the isolated camera store and confirms no previous camera; this is not a measured decryption of an existing pose), 36 samples/34visible, camera correct. These facts do not establish the missing 1088ms breakdown. In particular the camera read alone does not explain it.

Actual androidx.test core1.7.0 bytecode demonstrates an avoidable collection barrier: ActivityScenario.onActivity calls Instrumentation.waitForIdleSync before dispatching its callback when called offMain (ActivityScenario.javap.txt offsets35–45). NativeMapScene runs this method on its worker. The fixture used it after exposure for setContent and repeatedly to discover MapView/getMapAsync. A collector intended to witness incomplete loading therefore waited for Android idleness before it could collect it.

first-capture.patch acquires only the existing host reference through ActivityScenario before the opening request. setContent and discovery then use runOnMainSync, which dispatches the actual required Main work without the ActivityScenario idle barrier. Acquisition neither constructs MapView nor looks up a key or reads camera/cache; the pre-existing MapView refusal remains after acquisition. Reopen origin still precedes key lookup/decryption and first MapView. The clock is never reset. All foreground, window, ROI, actual camera/style and pixel guards remain unchanged. Cleanup still owns the Activity through NativeMapScene and clears the real evidence listeners normally.

Patch SHA256: e13aa760444d99b997348fcdf5c2deceee40a00fbd7db1605a6bb6f38bda4dac. Read-only git apply --check passed. No central modification, Gradle or ADB.

Pure CLI compilation and JUnit: 2 PASS, compiling the real unchanged opening-window/vector classifiers. The exact1088ms case remains incomplete and fails1s/300ms. A hypothetical early neutral witness followed by the same1559ms visible callback admits a complete observation window and seen-zone baseline while retaining the cold1sFAIL and300msFAIL. These tests establish contract preservation, not that the patched Android collector now achieves an early request. No fake renderer or physical success is claimed. Actual app/Android compilation and a fresh physical baseline remain necessary; no previous baseline becomes admissible.

The patch removes a demonstrated idle wait but does not quantify its contribution to1088ms or promise a deadline. Bitmap allocation, SDK initialization, style/network/render work and required Main dispatch retain their real costs. Existing C18 physical results are untouched and need no replay.

Health follow-up: both direct Main callbacks refuse destroyed or finishing captured hosts, with distinct composition/discovery diagnostics. No reacquisition, cancellation retry, clock reset or warmup is introduced. The two classifier tests remain unchanged and applicable.
