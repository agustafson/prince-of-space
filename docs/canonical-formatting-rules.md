# Canonical Formatting Rules (Normative)

This document is the canonical, normative rule set for Prince of Space formatter behavior.

- If this document conflicts with any other prose doc, this document wins.
- Any formatter behavior change or bugfix must align with this document.
- If behavior changes intentionally, update this document in the same PR and record the rationale in `docs/technical-decision-register.md`.

## Scope

These rules define output shape for Java formatting in `modules/core`.

- Preserve the contents of a `#!` header at the start of the source, followed by LF and the formatted Java body.
  Parser diagnostic line numbers include the header line. See TDR-032.

- Public configuration knobs are:
    - `indentStyle`
    - `indentSize`
    - `lineLength`
    - `wrapStyle`
    - `closingParenOnNewLine`
    - `trailingCommas`
    - `javaLanguageLevel`
- Continuation indent is derived as `2 * indentSize` and is not configurable.
- Any new public knob requires a TDR entry and updates to this file.

## Rule index

| Rule | Summary |
|------|---------|
| [Rule 1](#rule-1-idempotency-is-mandatory) | Idempotency |
| [Rule 2](#rule-2-braces-and-brace-placement) | Braces (always braced bodies; K&R `{`) |
| [Rule 3](#rule-3-indentation) | Block indent + continuation indent (`2 * indentSize`; chains exception in Rule 7) |
| [Rule 4](#rule-4-line-length-and-wrapping-trigger) | Line length / wrap trigger |
| [Rule 5](#rule-5-wrapstyle-must-be-construct-uniform) | `wrapStyle` uniformity (+ enum exception) |
| [Rule 6](#rule-6-wrapped-binaryoperator-chains) | Wrapped binary and operator chains |
| [Rule 7](#rule-7-method-chains) | Method chains |
| [Rule 8](#rule-8-closing-delimiter-placement) | Closing `)` / delimiter placement |
| [Rule 9](#rule-9-blank-lines) | Blank lines |
| [Rule 10](#rule-10-comments-and-annotation-safety) | Comments and annotations |

## Normative Rules

### Rule 1: Idempotency is mandatory

`format(format(x)) == format(x)` must hold for valid inputs.

**Meaning:** Output `y = format(x)` must be a **fixed point** — formatting `y` again must not change it. That property is **idempotency**. The default engine reaches that fixed point by **convergence**: it repeats parse→print passes until two consecutive outputs match (bounded budget), so callers typically get a stable result from **one** `format(x)` invocation. A benchmark-only single-pass mode skips convergence and **does not guarantee** this rule across all inputs.

### Rule 2: Braces and brace placement

- Control-flow bodies (`if/else/for/for-each/while/do`) are always braced.
- Opening braces use K&R style (same line as declaration/header).
- **Wrapped declaration headers (`extends` / `implements` / `permits` / `throws`):** when a class / interface / record / enum header wraps because a type clause does not fit on one line, the body's opening `{` follows the same `closingParenOnNewLine` policy used by Rule 8 for closing delimiters: with `closingParenOnNewLine=true` the `{` lands on its **own line** at the declaration's block-indent column; with `closingParenOnNewLine=false` it **trails the last clause item** inline. This preserves the K&R intent (visible body opener) while keeping the `{` consistent with how every other wrapped delimited structure is closed.
- **Labeled statements:** a labeled statement (`label: stmt`) prints the label and the labeled statement opener on the **same line** (`label: for (…) {`, `label: while (…) {`). Header and body wrapping of the statement then follow that statement's own rules unchanged.

### Rule 3: Indentation

- Block indentation is controlled by `indentStyle` + `indentSize`.
- Wrapped continuation lines are indented by `2 * indentSize` relative to the current block indentation. This follows the Oracle/IntelliJ convention and ensures parameters are always visually distinct from the method body.
- For wrapped delimited argument/parameter-like lists that open on an already-continued line, that `2 * indentSize` continuation step is measured from the line's effective continuation start column (for example after `?` / `:` or wrapped binary operators), not from natural block indent.
- Method chain continuations are an exception (see Rule 7): they use a single `indentSize` step rather than `2 * indentSize`, because chain segments are visually self-delimiting (each starts with `.`).

### Rule 4: Line length and wrapping trigger

- `lineLength` is the target width.
- A line of exactly `lineLength` fits; wrapping (and string chunking) is triggered only when a line would **exceed** `lineLength`. Whatever trails a value on the same line — the separator comma, or an inline `)` when `closingParenOnNewLine` is false — counts toward that line.
- If inline rendering exceeds `lineLength`, wrapping rules apply.
- If no safe break point exists, long lines may remain over limit.
- Escape ISO control characters in character and string literals, and non-whitespace ISO controls in text blocks, including C1 controls (`U+0080`-`U+009F`). Measure their emitted source spellings when wrapping, and preserve text-block whitespace used for incidental indentation.
- **Structure before strings (TDR-030):** a construct is wrapped at its own delimiters (argument lists, annotation element-value pairs, binary chains, ...) before any string literal in it is split into `+`-joined chunks. A literal is chunked only if it still overflows on its own line after that wrap.
- **Chunking keeps the expression's value:** the chunks of a literal concatenate to the original string. Because `.` and a cast both bind tighter than `+`, a chunked literal that is the target of a member access (method call, method reference, field access, array access, or qualified `new`) or the operand of a cast is wrapped in parentheses so that construct applies to the whole concatenation; an unparenthesized `"…" + "…".formatted(args)` would apply to the last chunk only.
- **Annotation values:** `@Name(a = 1, b = 2)` and `@Name(value)` that do not fit on one line wrap their element-value pairs (or the single member value) per Rule 5 (`wide` packs greedily, `balanced`/`narrow` use one per continuation line); the closing `)` follows Rule 8. A lone array-initializer or nested-annotation value keeps hugging the opening `(` and wraps through its own layout.

### Rule 5: WrapStyle must be construct-uniform

`wrapStyle` semantics are uniform across all wrapped constructs (arguments, parameters, type clauses, type parameters, chain segments, binary chains, array initializers, and similar lists):

- **Type clauses (`extends`, `implements`, `permits`, `throws`):** the same inline-fit check applies to every clause kind for a given `wrapStyle`, including `narrow` — a clause is emitted inline when it fits within `lineLength`; forced wrapping is not applied merely because `wrapStyle == narrow` when the clause would still fit on one line.

- `wide`: greedily pack items while respecting width. An item that carries a line comment (`//`) forces a line break after it, since the comment claims the rest of the line.
- `balanced`: either fully inline if it fits, or one item/operator segment per continuation line.
- `narrow`: always one item/operator segment per continuation line once in wrapped form.

**Enum constant lists (explicit exception):** `enum` constant declarations are never collapsed onto a shared line (`{ A, B, C }` on one line never appears; `wrapStyle` does **not** apply greedy packing across constants). Each constant occupies its own line after the enum’s `{` (comma-separated, then `;` when declarations follow). Empty enums remain `enum E { }` compatible with Rule 9 (no blank lines inside empty blocks beyond what the formatter already coalesces). See **TDR-023**.

**Per-constant anonymous bodies:** when one or more enum constants carry an anonymous class body (`CONST { … }`), the trailing comma between constants and the `;` introducing later member declarations attach to the closing `}` of the constant body. Separators never occupy a standalone line; this keeps enum separator tokens in their syntactic separator role rather than making them read as separate declarations. This is a correction to the TDR-023 enum exception, not a new policy carve-out.

### Rule 6: Wrapped binary/operator chains

- Wrapped binary/logical chains place operators at the start of continuation lines.
- Operator chain wrapping must follow Rule 5.

### Rule 7: Method chains

- A wrapped method chain places each chain segment on its own continuation line with leading `.`.
- Chain segments are indented by exactly **`indentSize`** (one block-indent unit) relative to the receiver's line, rather than the `2 * indentSize` continuation indent used for delimited list continuations (Rule 3). The leading `.` on every segment provides its own visual delimiter, so a single indent step is sufficient and reduces excess depth in deeply chained code (see TDR-015).
- When a wrapped method chain appears as an operand of a wrapped binary/logical chain (Rule 6), its segments are indented by one additional `indentSize` past the operator-line indent, so the chain remains visually distinct from the operator that introduces it.
- Wrapping decisions for chain segments still follow Rule 5 (`wide` / `balanced` / `narrow`).
- **Cast expressions in a chain receiver:** cast expressions (`(T) expr`) and the parenthesized cast wrappers around them are printed **inline** as part of the chain's receiver expression — they do not introduce their own indentation step. A wrapped chain whose receiver begins with one or more casts indents subsequent `.segment(…)` calls relative to the chain's normal anchor (per the bullets above), not relative to any cast boundary.

### Rule 8: Closing delimiter placement

For wrapped argument/parameter-like lists:

- `closingParenOnNewLine=true`: closing delimiter is on its own line at the opener's indentation column.
    - For nested wrapped calls with co-line openers (for example `outer(inner(`), closers may compact on one closer line (`));`, `)));`) instead of stacking one `)` per line.
    - For line-separated nested openers, closers remain on separate lines aligned to their corresponding opener lines.
- `closingParenOnNewLine=false`: closing delimiter remains on the final content line.
- **Trailing-lambda exception (TDR-021):** when the **last argument** of a wrapped call is a lambda — block- or expression-bodied — the leading arguments and the lambda header (`() -> {`, `(a, b) -> {`, `s ->`, `value ->`, etc.) stay on the call line, the lambda body wraps according to its own rules (block body via its block indent; expression body via the receiver chain or other inner wrap mechanic), and the closing `)` follows the lambda body inline (`});`, `))`, `.last())`, etc.) at the call's indent column **regardless of `closingParenOnNewLine`**. This matches palantir-java-format / Prettier / ktlint conventions and keeps the lambda visually coupled to the call. The opener line may slightly exceed `lineLength` as a soft tradeoff; the alternative (lambda header on its own line) reads worse. The exception does **not** apply when a *leading* argument is itself a block-bodied lambda or carries a leading line/block comment — those calls fall back to the standard per-arg wrapping path.
- **Wrapped lambda parameter list (TDR-022):** when a parenthesized lambda's formal parameter list itself wraps (multi-parameter list that does not fit), the closing `) ->` always lands on its own line aligned to the opener `(` column — same shape as a wrapped declaration parameter list — **regardless of `closingParenOnNewLine`**. Formal parameters cannot trail off the end of a long line because the `->` arrow needs to read as a continuation marker; pinning the closer to the opener column matches the general Rule 8 placement and keeps the param-list shape consistent with constructor/method declarations.

### Rule 9: Blank lines

- Remove blank lines between a leading `#!` header and the Java body.
- A blank line contains only whitespace. Apply these rules inside ordinary `/* ... */` comments too; lines containing `*` are not blank.
- Preserve blank lines inside text blocks, including those beside literal braces.
- Outside text blocks, collapse multiple blank lines to at most one.
- Outside text blocks, remove blank lines immediately after an opening brace or before a closing brace.

### Rule 10: Comments and annotation safety

- Translate Unicode escapes before tokenisation according to JLS 3.3, including backslash eligibility. Reject malformed eligible escapes, including those in comments.
- Reject Unicode escapes outside literal content when historical JDK 8/11 comment scanning and modern JLS eligibility differ, including raw backslash runs after block-comment stars. Report the raw source offset as `FormatResult.ParseFailure`, regardless of `javaLanguageLevel`. Escapes inside character, string and text-block content remain eligible for formatting.
- Reject Unicode-looking text after an isolated high surrogate and a backslash run, including inside literals. This includes raw backslashes before an escape and escaped backslashes before literal `u`. javac's surrogate lookahead can change escape eligibility after printing; report the raw source offset before parsing.
- Encode every backslash in comment content before literal `u` or an inserted Unicode escape as a Unicode backslash escape. Preserve decoded content across historical and modern compiler scanners, including block-comment openings and internal stars.
- Preserve comment semantics and placement intent.
- Keep a switch label's `:` and same-line suffix comments ending in a line comment together when they fit. Move the entire group of comments above the label if it needs more room and the move preserves source order.
- Emit each source comment once, in source order, on the first pass and after convergence. Preserve distinct comments with identical text. Comments inside argument lists stay at their argument boundary. A lone trailing line comment may lead its own statement or declaration when this does not cross other comments; mixed suffix groups retain their source order and association.
- Keep single-line block comments beside values and identifiers between their original neighboring tokens. For example, `null /* serviceName */,` labels that value; moving the comment past the comma associates it with the next argument. The same intent applies before a semicolon or identifier.
- Keep comments around `?`, `:` and the closing `)` of an `if` condition in their source token gap. Binary comments stay at the same operand boundary; wrapped layouts may print an operand's leading line comment before its operator. Nested receiver chains must not absorb those comments.
- Preserve type-use annotation semantics and declaration annotation correctness.
- Emit each annotation once and preserve repeated annotations. Source line breaks, indentation and
  placement between method modifiers must preserve the annotated declaration or type.
- Formatting must not change program meaning.

## Change Control

Any PR that changes formatter output shape must include:

1. tests demonstrating intended behavior,
2. showroom goldens regenerated when applicable,
3. updates to this document if the normative rule set changed,
4. a TDR entry when policy (not just bug parity) changed.
