package io.princeofspace.internal;

import com.github.javaparser.Position;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.comments.BlockComment;
import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.SimpleName;
import com.github.javaparser.ast.nodeTypes.NodeWithTypeArguments;
import com.github.javaparser.printer.SourcePrinter;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.IndentStyle;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Shared printing context passed to all delegate formatters. Wraps the output printer, formatter
 * configuration, and visitor dispatch so that delegates can print and recurse without depending on
 * the visitor class directly.
 */
@SuppressWarnings("VoidUsed")
record LayoutContext(FormatterConfig fmt, SourcePrinter printer, PrincePrettyPrinterVisitor visitor) {

    /** Like {@link AutoCloseable} but {@link #close()} does not throw checked exceptions (try-with-resources friendly). */
    @FunctionalInterface
    interface SilentCloseable extends AutoCloseable {
        @Override
        void close();
    }

    /** Returns the active formatter configuration. */
    FormatterConfig config() {
        return fmt;
    }

    // ── output primitives ─────────────────────────────────────────────────────

    /** Writes text to the output stream without a newline. */
    void print(String text) {
        printer.print(text);
    }

    /** Writes a newline to the output stream. */
    void println() {
        printer.println();
    }

    /** Returns the current output column. */
    int column() {
        return printer.getCursor().column;
    }

    // ── indentation ───────────────────────────────────────────────────────────

    /** Increases indentation level by one unit. */
    void indent() {
        printer.indent();
    }

    /** Decreases indentation level by one unit. */
    void unindent() {
        printer.unindent();
    }

    /** Aligns indentation to a target column with a safe fallback. */
    void indentWithAlignToSafe(int targetColumn) {
        try {
            printer.indentWithAlignTo(targetColumn);
        } catch (IllegalStateException ex) {
            printer.indent();
        }
    }

    /**
     * Pads the current line until the cursor reaches at least {@code targetColumn} (0-based, per
     * {@link com.github.javaparser.Position#getColumn}). Handles tab indents via
     * {@link #indentWithAlignToSafe}; for spaces, materializes lazy block-indent from
     * {@link com.github.javaparser.printer.SourcePrinter} (see below) before measuring so callers
     * do not double-count indent when aligning after {@link #println()}.
     *
     * <p>Right after {@code println()}, {@link com.github.javaparser.printer.SourcePrinter} reports
     * column 0 even though the next {@code print()} will lazily emit the current block-indent
     * prefix; printing {@code targetColumn} raw spaces in that state would double-count the indent
     * (yielding {@code blockIndent + targetColumn}). This method forces materialization with an empty
     * {@code print("")} before padding when using spaces.
     */
    void padToColumn(int targetColumn) {
        if (fmt.indentStyle() == IndentStyle.TABS) {
            indentWithAlignToSafe(targetColumn);
            return;
        }
        printer.print("");
        int c = column();
        if (targetColumn > c) {
            print(" ".repeat(targetColumn - c));
        }
    }

    /**
     * R3: one continuation-indent step (always {@code 2 * indentSize} — see
     * {@link FormatterConfig#continuationIndentSize()}), used for wrapped parameters, ternary arms,
     * for-header lines, and similar (not for method-chain segments; use {@link #printChainIndent}).
     * No-op while a wrapped comma-separated {@code (...)} argument list has pushed extra printer
     * indents (see {@link PrincePrettyPrinterVisitor#enterWrappedDelimitedListScope()}) so nested
     * continuations do not double-count; use {@link #printRawContinuation()} for angle-bracket type
     * lists that still need an explicit step inside that scope.
     */
    void printCont() {
        if (visitor.isWrappedDelimitedListScopeActive()) {
            return;
        }
        printRawContinuation();
    }

    /**
     * R3 continuation spaces/tabs even when a wrapped {@code (...)} list has pushed extra printer
     * indents (used for {@code <T, U>} type-parameter breaks inside an argument expression, where an
     * extra step beyond the list indent is still required).
     */
    void printRawContinuation() {
        if (fmt.indentStyle() == IndentStyle.TABS) {
            printer.print("\t".repeat(fmt.continuationIndentSize()));
        } else {
            printer.print(" ".repeat(fmt.continuationIndentSize()));
        }
        visitor.markContinuationLineStartColumn(column());
    }

    void enterWrappedDelimitedListScope() {
        visitor.enterWrappedDelimitedListScope();
    }

    void exitWrappedDelimitedListScope() {
        visitor.exitWrappedDelimitedListScope();
    }

    /**
     * Enters a wrapped-delimited-list indent scope when {@code enabled}; {@link SilentCloseable#close()
     * close()} exits. Use {@code try}-with-resources so paired exit always runs.
     */
    SilentCloseable wrappedDelimitedListScope(boolean enabled) {
        if (!enabled) {
            return () -> {};
        }
        enterWrappedDelimitedListScope();
        return () -> exitWrappedDelimitedListScope();
    }

    /**
     * Prints a single block-indent unit, used as the chain-continuation indent.
     *
     * <p>Method chains are visually self-delimiting (each wrapped segment starts with {@code .}),
     * so they only need one indent level to remain readable instead of the {@code 2 * indentSize}
     * used for delimited list continuations. See {@code docs/canonical-formatting-rules.md} Rule 7
     * and TDR-015.
     */
    void printChainIndent() {
        if (fmt.indentStyle() == IndentStyle.TABS) {
            printer.print("\t".repeat(fmt.indentSize()));
        } else {
            printer.print(" ".repeat(fmt.indentSize()));
        }
    }

    /** Prints extra indentation used by narrow wrapped lists. */
    void printNarrowListIndent() {
        if (fmt.indentStyle() == IndentStyle.TABS) {
            printer.print("\t".repeat(fmt.continuationIndentSize() * 2));
        } else {
            printer.print(" ".repeat(fmt.continuationIndentSize() * 2));
        }
    }

    // ── width estimation ──────────────────────────────────────────────────────

    /** Returns whether adding width would exceed configured line length. */
    boolean wouldExceedLineLength(int additionalWidth) {
        return column() + additionalWidth > fmt.lineLength();
    }

    // ── visitor dispatch ──────────────────────────────────────────────────────

    /** Delegates node formatting back through the visitor. */
    void accept(Node node, Void arg) {
        visitor.printExpressionBoundaryComments(node, arg);
        visitor.inlineBlockComments.printBefore(node, printer);
        node.accept(visitor, arg);
        visitor.inlineBlockComments.printAfter(node, printer);
        if (node instanceof AnnotationExpr annotation) {
            visitor.printAnnotationSuffixComments(annotation, arg);
        }
    }

    /** Prints a method name while retaining an inline comment before the identifier. */
    void printMethodName(SimpleName name) {
        List<Comment> prefix = CommentUtils.takeSelectorPrefix(name);
        if (!prefix.isEmpty()) {
            Position left = CommentUtils.previousCodeToken(name.getTokenRange().orElseThrow().getBegin())
                    .orElseThrow().getRange().orElseThrow().end;
            visitor.printOperatorComments(prefix, left);
        }
        visitor.inlineBlockComments.printBefore(name, printer);
        print(name.asString());
        visitor.inlineBlockComments.printAfter(name, printer);
        visitor.printOperatorComments(CommentUtils.takeSelectorSuffix(name), name.getEnd().orElseThrow());
    }

    boolean printReceiverTrailingComments(MethodCallExpr call) {
        return visitor.printOperatorComments(CommentUtils.takeReceiverTrailingComments(call),
                call.getScope().orElseThrow().getEnd().orElseThrow(), false, " ");
    }

    void printChainDot(MethodCallExpr call) {
        for (Comment comment : CommentUtils.takeChainDotPrefix(call)) {
            printComment(Optional.of(comment), null);
        }
        print(".");
        List<Comment> suffix = CommentUtils.takeChainDotSuffix(call);
        if (!suffix.isEmpty()) {
            Position dotEnd = CommentUtils.nextCodeToken(call.getScope().orElseThrow()
                            .getTokenRange().orElseThrow().getEnd())
                    .orElseThrow().getRange().orElseThrow().end;
            visitor.printOperatorComments(suffix, dotEnd);
        }
    }

    /**
     * Formats the node using {@link PrincePrettyPrinterVisitor#defaultVisit} (stock pretty-printer
     * handling for {@link com.github.javaparser.ast.expr.BinaryExpr} and
     * {@link com.github.javaparser.ast.expr.MethodCallExpr} only). Prefer {@link #accept} for other
     * node types.
     */
    void acceptDefaultBinaryExprOrMethodCall(Node node, Void arg) {
        visitor.defaultVisit(node, arg);
    }

    // ── comment handling ──────────────────────────────────────────────────────

    /** Emits a node-associated comment using visitor rules. */
    void printComment(Optional<Comment> comment, Void arg) {
        visitor.doPrintComment(comment, arg);
    }

    void printInlineComment(Comment comment) {
        visitor.doPrintInlineComment(comment);
    }

    void printBeforeClosingParenComments(Node declaration) {
        visitor.printBeforeClosingParenComments(declaration);
    }

    boolean printOperatorComments(List<Comment> comments, Position leftEnd) {
        return visitor.printOperatorComments(comments, leftEnd);
    }

    /** Emits orphan comments that appear before a given child node. */
    void printOrphanCommentsBeforeThisChildNode(Node node) {
        visitor.printOrphanCommentsBeforeThisChildNode(node);
    }

    /**
     * Emits a block comment as multi-line, re-indented at {@code anchorColumn}, with internal blank
     * separator lines preserved as bare ` *` lines. Trailing blank lines are discarded. Always ends
     * with a newline.
     */
    void printNormalizedBlockComment(BlockComment blockComment, int anchorColumn) {
        String[] lines = blockComment.getContent().split("\\R", -1);
        print("/*");
        println();
        boolean printedContentLine = false;
        boolean pendingBlank = false;
        for (String line : lines) {
            String trimmed = line.stripLeading();
            if (trimmed.isEmpty()) {
                if (printedContentLine) {
                    pendingBlank = true;
                }
                continue;
            }
            if (pendingBlank) {
                padToColumn(anchorColumn);
                print(" *");
                println();
                pendingBlank = false;
            }
            padToColumn(anchorColumn);
            if (trimmed.startsWith("*")) {
                print(" " + trimmed);
            } else {
                print(" * " + trimmed);
            }
            println();
            printedContentLine = true;
        }
        if (!printedContentLine) {
            padToColumn(anchorColumn);
            print(" *");
            println();
        }
        padToColumn(anchorColumn);
        print(" */");
        println();
    }

    // ── inherited declaration helpers ─────────────────────────────────────────

    /** Delegates modifier printing to visitor inherited helper. */
    void printModifiers(NodeList<?> modifiers) {
        visitor.doPrintModifiers(modifiers);
    }

    /** Delegates member-annotation printing to visitor inherited helper. */
    void printMemberAnnotations(Collection<AnnotationExpr> annotations, Void arg) {
        visitor.doPrintMemberAnnotations(annotations, arg);
    }

    /** Delegates generic annotation printing to visitor inherited helper. */
    void printAnnotations(NodeList<AnnotationExpr> annotations, boolean lineBreaks, Void arg) {
        visitor.doPrintAnnotations(annotations, lineBreaks, arg);
    }

    /** Delegates type-argument printing to visitor inherited helper. */
    void printTypeArgs(NodeWithTypeArguments<?> node, Void arg) {
        visitor.doPrintTypeArgs(node, arg);
    }

    /** Delegates argument-list printing to the visitor override. */
    <T extends Expression> void printArguments(NodeList<T> args, Void arg) {
        visitor.doPrintArguments(args, arg);
    }

    /** Delegates member printing (blank lines between members) to the visitor override. */
    void printMembers(NodeList<BodyDeclaration<?>> members, Void arg) {
        visitor.doPrintMembers(members, arg);
    }

    /** Delegates compact-class member printing to the visitor inherited helper. */
    void printCompactClassMembers(NodeList<BodyDeclaration<?>> members, Void arg) {
        visitor.doPrintCompactClassMembers(members, arg);
    }

    /** Emits trailing orphan comments for a node (closing-brace placement rules). */
    void printOrphanCommentsEnding(Node node) {
        visitor.doPrintOrphanCommentsEnding(node);
    }

    /**
     * Prints a raw Java string value as quoted chunks joined by {@code +}, matching
     * {@link PrincePrettyPrinterVisitor#visit(com.github.javaparser.ast.expr.StringLiteralExpr, Void)}
     * for long literals so literal-only {@code +} chains round-trip idempotently.
     */
    void emitChunkedStringLiteral(String raw) {
        visitor.emitChunkedStringLiteral(raw);
    }
}
