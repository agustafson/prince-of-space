package io.princeofspace.internal;

import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.comments.BlockComment;
import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.comments.LineComment;
import com.github.javaparser.ast.expr.ArrayInitializerExpr;
import com.github.javaparser.ast.expr.Expression;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.IndentStyle;
import io.princeofspace.model.WrapStyle;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.ListIterator;
import java.util.Optional;

import static com.github.javaparser.utils.Utils.isNullOrEmpty;

/** Formats array initializer expressions using the same wrap vocabulary as other comma lists. */
@SuppressWarnings("VoidUsed")
final class ArrayInitializerFormatter {
    private final LayoutContext ctx;
    private final FormatterConfig fmt;
    private final ArgumentListFormatter argumentListFormatter;

    ArrayInitializerFormatter(LayoutContext ctx, ArgumentListFormatter argumentListFormatter) {
        this.ctx = ctx;
        this.fmt = ctx.config();
        this.argumentListFormatter = argumentListFormatter;
    }

    // R4: inline vs multi-line from flat width; R5: WIDE packs, BALANCED/NARROW one element per line;
    // R3: continuation before elements; optional trailing comma when multiline (FormatterConfig#trailingCommas).
    void format(ArrayInitializerExpr n, Void arg) {
        removeMirroredTrailingComments(n.getValues());
        ctx.printOrphanCommentsBeforeThisChildNode(n);
        ctx.printComment(n.getComment(), arg);
        boolean hasOrphanComments = !n.getOrphanComments().isEmpty();
        boolean nestedArrayInitializer =
                n.getParentNode().map(parent -> parent instanceof ArrayInitializerExpr).orElse(false);
        int openBraceColumn = ctx.column();
        ctx.print("{");
        if (!isNullOrEmpty(n.getValues())) {
            int arrayFlat = ctx.column() + WidthMeasurer.argumentsFlatWidthForMethodCalls(n.getValues(), fmt) + 2;
            // Interior leading comments cannot fit inline: the default block-comment visitor emits a
            // trailing newline that breaks {a, /* sep */ b} layout and prevents convergence. Force
            // multi-line whenever any value carries a leading line/block comment.
            boolean hasInteriorComment =
                    hasOrphanComments || anyValueHasLeadingLineOrBlockComment(n.getValues());
            boolean multi = arrayFlat > fmt.lineLength() || hasInteriorComment
                    || (fmt.wrapStyle() == WrapStyle.NARROW && n.getValues().size() > 1);
            // Nested initializers align elements under the inner `{` column (openBraceColumn +
            // continuation indent); top-level arrays use normal continuation indent — clearer columns for 2D+ literals.
            if (multi) {
                if (fmt.wrapStyle() == WrapStyle.WIDE && !hasInteriorComment) {
                    // R5 wide: greedily pack until line full (same list policy as other wide lists).
                    argumentListFormatter.printGreedyCommaLines(n.getValues(), arg, 2, 0);
                    if (fmt.trailingCommas()) {
                        ctx.print(",");
                        ctx.println();
                    }
                    ctx.print("}");
                } else {
                    printTallInitializer(n, arg, openBraceColumn, nestedArrayInitializer);
                }
            } else {
                printInlineInitializer(n, arg);
                ctx.print("}");
            }
        } else if (hasOrphanComments && nestedArrayInitializer && fmt.indentStyle() == IndentStyle.TABS) {
            // Save the closing alignment before comment printing changes SourcePrinter's last indent.
            int nestedOpenBraceColumn = ctx.column() - 1;
            ctx.indentWithAlignToSafe(nestedOpenBraceColumn);
            ctx.println();
            ctx.indentWithAlignToSafe(nestedOpenBraceColumn + fmt.continuationIndentSize());
            ctx.printOrphanCommentsEnding(n);
            ctx.unindent();
            ctx.print("}");
            ctx.unindent();
        } else if (hasOrphanComments) {
            ctx.println();
            if (nestedArrayInitializer) {
                ctx.padToColumn(openBraceColumn + fmt.continuationIndentSize());
            } else {
                ctx.printCont();
            }
            ctx.indentWithAlignToSafe(ctx.column());
            ctx.printOrphanCommentsEnding(n);
            ctx.unindent();
            if (nestedArrayInitializer) {
                ctx.padToColumn(openBraceColumn);
            }
            ctx.print("}");
        } else {
            ctx.print("}");
        }
    }

    private static boolean anyValueHasLeadingLineOrBlockComment(NodeList<Expression> values) {
        for (Expression v : values) {
            Optional<Comment> c = v.getComment();
            if (c.isPresent() && (c.get() instanceof LineComment || c.get() instanceof BlockComment)) {
                return true;
            }
        }
        return false;
    }

    private static void removeMirroredTrailingComments(NodeList<Expression> values) {
        IdentityHashMap<Comment, Expression> owners = new IdentityHashMap<>();
        for (Expression value : values) {
            if (value.getComment().orElse(null) instanceof LineComment comment
                    && CommentUtils.hasTrailingLineOrBlockComment(value)) {
                // JavaParser shares a row's trailing comment across its values; keep the last owner.
                Expression previous = owners.put(comment, value);
                if (previous != null) {
                    previous.removeComment();
                }
            }
        }
    }

    private void printTallInitializer(
            ArrayInitializerExpr n,
            Void arg,
            int openBraceColumn,
            boolean alignToNestedArrayBrace) {
        int nestedElementColumn = openBraceColumn + fmt.continuationIndentSize();
        ctx.println();
        if (alignToNestedArrayBrace) {
            ctx.padToColumn(nestedElementColumn);
        } else {
            ctx.printCont();
        }
        int elementColumn = ctx.column();
        for (ListIterator<Expression> i = n.getValues().listIterator(); i.hasNext(); ) {
            Expression expr = i.next();
            Optional<Comment> trailing = expr.getComment()
                    .filter(comment -> comment instanceof LineComment)
                    .filter(comment -> CommentUtils.hasTrailingLineOrBlockComment(expr));
            trailing.ifPresent(comment -> expr.removeComment());
            printValueWithLeadingComment(expr, arg, elementColumn);
            if (i.hasNext() || fmt.trailingCommas()) {
                ctx.print(",");
            }
            trailing.ifPresent(comment -> {
                Expression next = i.hasNext() ? n.getValues().get(i.nextIndex()) : null;
                printBlocksBeforeTrailingComment(n, expr, next, comment);
                ctx.print(" //");
                String content = comment.getContent();
                if (!content.isEmpty() && !content.startsWith(" ")) {
                    ctx.print(" ");
                }
                ctx.print(content);
            });
            if (i.hasNext()) {
                ctx.println();
                if (alignToNestedArrayBrace) {
                    ctx.padToColumn(nestedElementColumn);
                } else {
                    ctx.printCont();
                }
            }
        }
        ctx.println();
        ctx.indentWithAlignToSafe(elementColumn);
        ctx.printOrphanCommentsEnding(n);
        ctx.unindent();
        if (alignToNestedArrayBrace) {
            ctx.padToColumn(openBraceColumn);
        }
        ctx.print("}");
    }

    private void printBlocksBeforeTrailingComment(
            ArrayInitializerExpr array, Expression value, @Nullable Expression next, Comment trailing) {
        if (value.getRange().isEmpty() || trailing.getRange().isEmpty()) {
            return;
        }
        // JavaParser splits separator comments between array orphans and the next value's owner.
        var blocks = new ArrayList<>(array.getOrphanComments());
        if (next != null) {
            next.getComment().ifPresent(blocks::add);
        }
        blocks.removeIf(block -> !(block instanceof BlockComment)
                || block.getRange().isEmpty()
                || !value.getRange().orElseThrow().end.isBefore(block.getRange().orElseThrow().begin)
                || !block.getRange().orElseThrow().end.isBefore(trailing.getRange().orElseThrow().begin));
        blocks.sort(Comparator.comparing(block -> block.getRange().orElseThrow().begin));
        for (Comment block : blocks) {
            ctx.print(" /*" + block.getContent() + "*/");
            if (block.isOrphan()) {
                block.remove();
            } else if (next != null) {
                next.removeComment();
            }
        }
    }

    /**
     * Emits a value at {@code elementColumn}, normalizing any leading line/block comment so the
     * default visitor's trailing newline cannot break the multi-line layout. Mutates the AST by
     * stripping the comment for the remainder of this pass; the convergence loop re-parses each
     * pass, so this does not leak across iterations.
     */
    private void printValueWithLeadingComment(Expression expr, Void arg, int elementColumn) {
        Optional<Comment> leading = expr.getComment();
        if (leading.isEmpty()) {
            ctx.accept(expr, arg);
            return;
        }
        // Orphans that sit before this expression in the parent's child list must precede the node's
        // owned leading comment (source order). Printing owned first then delegating to accept() would
        // emit orphans second — JavaParser may attach either comment as owned vs orphan across
        // re-parses, so wrong order oscillates between permutations and prevents convergence.
        ctx.printOrphanCommentsBeforeThisChildNode(expr);
        Comment c = leading.get();
        if (c instanceof BlockComment bc) {
            ctx.printNormalizedBlockComment(bc, elementColumn);
            ctx.padToColumn(elementColumn);
            expr.removeComment();
            ctx.accept(expr, arg);
        } else if (c instanceof LineComment lc) {
            ctx.print("//");
            String content = lc.getContent();
            if (!content.isEmpty() && !content.startsWith(" ")) {
                ctx.print(" ");
            }
            ctx.print(content);
            ctx.println();
            ctx.padToColumn(elementColumn);
            expr.removeComment();
            ctx.accept(expr, arg);
        } else {
            ctx.accept(expr, arg);
        }
    }

    private void printInlineInitializer(ArrayInitializerExpr n, Void arg) {
        for (Iterator<Expression> i = n.getValues().iterator(); i.hasNext(); ) {
            Expression expr = i.next();
            ctx.accept(expr, arg);
            if (i.hasNext()) {
                ctx.print(", ");
            }
        }
    }
}
