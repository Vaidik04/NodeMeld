# SwarmOS Workflow DAG Engine

**Status**: Implemented & Tested (Phase 5/6)  
**Package**: `org.swarmos.domain.workflow`

---

## 1. Engine Overview

A declarative, strictly acyclic, allow-listed Workflow DAG engine that enables multi-stage processing pipelines without cloud intermediaries or arbitrary code execution.

```
┌───────────────────────┐
│ Image Normalization   │
└──────────┬────────────┘
           │
┌──────────▼────────────┐
│   Bundled ML Kit OCR  │
└──────────┬────────────┘
           │
┌──────────▼────────────┐
│   Text Normalization  │
└──────────┬────────────┘
           │
┌──────────▼────────────┐
│Pattern Redact Preview │
└───────────────────────┘
```

---

## 2. Strict Allow-Listed Node Kinds

| Node Kind | Task Type Identifier | Status |
|---|---|---|
| `IMAGE_NORMALIZE` | `TASK_TYPE_IMAGE_NORMALIZE` | Implemented |
| `OCR_MLKIT` | `TASK_TYPE_OCR_MLKIT` | Implemented |
| `QR_BARCODE` | `TASK_TYPE_QR_BARCODE` | Implemented |
| `TEXT_NORMALIZE` | `TASK_TYPE_TEXT_NORMALIZE` | Implemented |
| `PATTERN_REDACT` | `TASK_TYPE_PATTERN_REDACT` | Implemented |

> [!CAUTION]
> Remote code execution, shell commands, dynamic scripts, and unallowlisted plugins are strictly rejected by `WorkflowValidator.validate()`.

---

## 3. Built-In Workflow Templates

### Template 1: Document Intelligence Pipeline
- **Node 1**: `normalize_img` (`IMAGE_NORMALIZE`) — Enforces 40MP limit, 2560px edge cap, EXIF rotation.
- **Node 2**: `ocr_exec` (`OCR_MLKIT`) — Bundled on-device Latin / Devanagari OCR.
- **Node 3**: `text_clean` (`TEXT_NORMALIZE`) — Collapses repeated whitespace, standardizes quotes, trims lines.
- **Node 4**: `redaction_preview` (`PATTERN_REDACT`) — Regex preview for emails, phone numbers, numeric IDs.

### Template 2: Media Triage Pipeline
- **Node 1**: `normalize_prep` (`IMAGE_NORMALIZE`) — Normalizes input image.
- **Node 2**: `qr_decode` (`QR_BARCODE`) — Scans for 1D/2D barcodes in parallel with OCR.
- **Node 3**: `ocr_text` (`OCR_MLKIT`) — Extracts readable text.

---

## 4. Verification & Validation Rules

`WorkflowValidator.validate()` checks:
1. **Uniqueness**: Every node ID within the workflow must be unique.
2. **Acyclicity**: Depth-First Search with recursion stack detects cycles; cyclic DAGs are rejected.
3. **Allowlist Integrity**: Every node must map to a compiled-in allowlisted task type.
4. **Edge Validity**: All edges must connect existing nodes in the DAG.

---

## 5. Orchestration State Machine

```
BLOCKED_BY_DEPENDENCY ──(prerequisites succeed)──► READY ──► QUEUED ──► RUNNING ──► SUCCEEDED
                                                                             │
                                                                             ▼
                                                                           FAILED
                                                                             │
                                              (downstream nodes) ────────────▼
                                                                          SKIPPED
```
- When an upstream node fails, all dependent downstream nodes automatically transition to `SKIPPED` with failure code `UPSTREAM_FAILED`.
- Intermediate checkpoints and run states are durably stored in Room (`workflow_runs` and `workflow_node_runs`).
