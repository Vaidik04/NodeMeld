# ADR-002: Bundled ML Kit Text Recognition as Mandatory OCR Executor

**Date**: 2026-10-30  
**Status**: Accepted

## Context

SwarmOS requires an on-device OCR capability that functions after initial install without subsequent model downloads, supporting the "offline after install" demo constraint.

## Decision

Use **bundled ML Kit Text Recognition** (`com.google.mlkit:text-recognition:16.0.1`) as the mandatory default OCR executor. The bundled Latin script model is packaged inside the APK/AAB.

The Devanagari script model (`com.google.mlkit:text-recognition-devanagari:16.0.1`) is also included but is a secondary path.

## Rationale

1. Bundled models are available immediately without just-in-time downloads.
2. No internet required after install — satisfies offline demo requirement.
3. Official ML Kit documentation confirms bundled vs Play Services delivery trade-off: bundled adds ~8–15 MB per script/ABI but guarantees model availability.
4. Latin script covers the primary test document use case.

## Consequences

- APK/AAB size is larger (~60+ MB due to native `.so` libraries). Acceptable for research demo; AAB delivery would allow per-ABI splits in production.
- OCR accuracy depends on image quality, resolution, lighting, orientation, and font. Results are never guaranteed accurate.
- Devanagari bundled model has been added; actual on-device quality must be measured before claiming Hindi/Sanskrit support.
- The `executorVersion` string (`MLKit-Text-16.0.1`) is versioned to enable compatibility checks in the capability negotiation protocol.

## Alternatives Considered

- **Play Services delivered models**: Smaller install, but may require download before first use — breaks offline demo.
- **LiteRT custom model**: No suitable free/licensed OCR model identified at research cut-off; requires model sourcing and ABI validation.
- **Tesseract**: Older, not natively Android-optimized; requires additional JNI bridging.
