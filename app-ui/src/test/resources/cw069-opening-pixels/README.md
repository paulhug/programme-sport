# CW-UX27-069 opening-pixel calibration

The PNG files are **byte-for-byte original public synthetic map captures**, named by SHA-256.
No resize, colour change, recompression, crop, or generated image has been stored here.
`manifest.tsv` retains all 50 capture identities and original request/callback times:
46 source11 opening frames (`3f45889b`, PR285 comment6605647676) and four source8
neutral reopen frames (`aa3e0f75`, comment6599929495). Ten unique PNGs occupy243206bytes.

Claude decision: comment6605778181, commit9fc2f0a82fc347abc94a9c5d292c3d60cffd9636.
The exact interior ROI remains x[10%,90%), y[10%,85%), excluding outer edges/footer;
quarters split at the actual image centre. Every ROI pixel is counted (32128 at160x335).
Each quarter needs at least60% opaque pixels different from#F0EEE5 (inclusive±3/channel).
The window must be opaque throughout the ROI. Mean RGB8 population variance is measured
on the same ROI, with threshold192 squared-channel units to reject uniform placeholders.

Calibration: source11 blank frame0 has variance129.264; detailed frames8..45 have
249.138..609.984; the four source8 reopens have29.478. All38 detailed frames pass;
all eight preliminary source11 frames and four source8 reopens fail. Sparse-marker,
solid-colour, transparency and exact60% boundary countercases are in the unit suite.
The first admitted original request/callback remains896/900ms. This offline reanalysis
does not replace the original native FAILED, qualify reopening, or measure GPU/FPS.
The oracle is only for the fixed OSM opening fixture, never arbitrary terrain/pan/zoom.
