package io.princeofspace.internal;

import com.github.javaparser.JavaToken;
import com.github.javaparser.Position;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Modifier;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.comments.BlockComment;
import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.comments.LineComment;
import com.github.javaparser.ast.comments.MarkdownComment;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.ArrayInitializerExpr;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.expr.EnclosedExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.LambdaExpr;
import com.github.javaparser.ast.expr.MemberValuePair;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NormalAnnotationExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.expr.SimpleName;
import com.github.javaparser.ast.expr.SingleMemberAnnotationExpr;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import com.github.javaparser.ast.expr.SwitchExpr;
import com.github.javaparser.ast.expr.TextBlockLiteralExpr;
import com.github.javaparser.ast.nodeTypes.NodeWithArguments;
import com.github.javaparser.ast.nodeTypes.NodeWithVariables;
import com.github.javaparser.ast.stmt.AssertStmt;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.CatchClause;
import com.github.javaparser.ast.stmt.ExplicitConstructorInvocationStmt;
import com.github.javaparser.ast.stmt.ExpressionStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.ReturnStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.stmt.SwitchStmt;
import com.github.javaparser.ast.stmt.ThrowStmt;
import com.github.javaparser.ast.stmt.TryStmt;
import com.github.javaparser.ast.type.ArrayType;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.ast.type.Type;
import com.github.javaparser.ast.type.TypeParameter;
import com.github.javaparser.ast.type.UnionType;
import com.github.javaparser.printer.DefaultPrettyPrinterVisitor;
import com.github.javaparser.printer.configuration.DefaultPrinterConfiguration.ConfigOption;
import com.github.javaparser.printer.configuration.PrinterConfiguration;
import com.github.javaparser.utils.PositionUtils;
import io.princeofspace.model.FormatterConfig;
import io.princeofspace.model.WrapStyle;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static com.github.javaparser.utils.Utils.isNullOrEmpty;

/**
 * Width-aware pretty printer driven by {@link FormatterConfig}. Extends JavaParser's default visitor
 * and overrides layout for chains, wrapping, type clauses, try-with-resources, and array literals.
 *
 * <p>Acts as a thin coordinator: each {@code visit} method delegates to a focused formatter class
 * through a shared {@link LayoutContext}.
 *
 * <p>Canonical rules cross-reference (see {@code docs/canonical-formatting-rules.md}):
 * <ul>
 *   <li>R1: idempotency is mandatory</li>
 *   <li>R2: braces and brace placement (K&amp;R, forced bodies)</li>
 *   <li>R3: block indent and {@code 2 * indentSize} continuation indent (see {@link
 *       io.princeofspace.model.FormatterConfig#continuationIndentSize()})</li>
 *   <li>R4: line length as wrap trigger; overflow when no safe break</li>
 *   <li>R5: construct-uniform {@code wrapStyle} semantics</li>
 *   <li>R6: binary/operator chains (operators at continuation line start)</li>
 *   <li>R7: method chains (one {@code .segment()} per line; chain indent is one {@code indentSize})</li>
 *   <li>R8: closing delimiter placement for wrapped lists</li>
 *   <li>R9: blank-line normalization</li>
 *   <li>R10: comment and type-use annotation safety</li>
 * </ul>
 */
@SuppressWarnings("VoidUsed")
final class PrincePrettyPrinterVisitor extends DefaultPrettyPrinterVisitor {
    private static final int TERNARY_OPERATOR_WIDTH = 3; // " ? " / " : "
    private static final int SINGLE_ITEM_COUNT = 1;
    private static final int SWITCH_GUARD_KEYWORD_WIDTH = 6; // " when "
    /** Width of {@code for (} in header flat-width and wrap heuristics. */
    private static final int FOR_LOOP_OPEN_PREFIX_WIDTH = 5;
    /** Width of the closing {@code )} in {@code for (...)} one-line width estimates. */
    private static final int FOR_LOOP_HEADER_CLOSING_PAREN_WIDTH = 1;
    /**
     * Width of {@code " : "} between variable and iterable in a one-line for-each width estimate
     * (unwrapped form uses a space on each side of {@code :}).
     */
    private static final int FOR_EACH_INLINE_SEPARATOR_WIDTH = 3;

    private final FormatterConfig fmt;
    /** Matches {@link FormatterConfig#DEFAULT_PRINTER_LINE_SEPARATOR} / JavaParser {@code END_OF_LINE_CHARACTER}. */
    private final String printerEndOfLine;
    final LayoutContext ctx;
    private final BinaryExprFormatter binaryExprFormatter;
    private final MethodChainFormatter methodChainFormatter;
    private final ArgumentListFormatter argumentListFormatter;
    private final TypeClauseFormatter typeClauseFormatter;
    private final DeclarationFormatter declarationFormatter;
    private final StringLiteralFormatter stringLiteralFormatter;
    private final ArrayInitializerFormatter arrayInitializerFormatter;
    final InlineBlockComments inlineBlockComments = new InlineBlockComments();

    /**
     * When {@code > 0}, {@link ArgumentListFormatter} continuation lines rely on printer indent from
     * {@link #enterWrappedDelimitedListScope()} instead of explicit {@link LayoutContext#ctx.printCont()}
     * so nested wrapped {@code (...)} lists stack R3 continuation correctly.
     */
    private int wrappedDelimitedListScopeDepth;
    /**
     * Tracks argument-list opener line numbers so nested co-line closers can compact to one closer run.
     * Plain {@code int[]}-backed stack to avoid {@link Integer} autoboxing on a hot path: every method
     * call in the AST pushes/peeks/pops here, so the per-visit allocations of a boxed stack add up.
     */
    private static final int ARGUMENT_LIST_OPENER_LINES_INITIAL_CAPACITY = 8;

    private int[] argumentListOpenerLines = new int[ARGUMENT_LIST_OPENER_LINES_INITIAL_CAPACITY];

    private int argumentListOpenerLinesTop = -1;
    /** True while printing a co-line nested closer run like {@code ));} on a single closer line. */
    private boolean compactArgumentCloserRunActive;
    /** Effective start column for a continuation line produced by printCont/printRawContinuation. */
    private int continuationLineStartColumn = -1;

    /**
     * Line number on which {@link #continuationLineStartColumn} was recorded. The recorded column is
     * only meaningful for the immediately following nested wrapped {@code (...)} list on the same
     * line; once the printer moves to a different line (a new statement, a regenerated continuation,
     * or any inline newline) the stored column becomes stale and must not be consumed by
     * {@link #enterWrappedDelimitedListScope()}, otherwise nested call indents stack two continuation
     * units in one transition (see scenario 50 / Rule 3 max-jump property).
     */
    private int continuationLineStartLine = -1;

    PrincePrettyPrinterVisitor(PrinterConfiguration configuration, FormatterConfig fmt, String printerEndOfLine) {
        super(configuration);
        this.fmt = fmt;
        this.printerEndOfLine = Objects.requireNonNull(printerEndOfLine, "printerEndOfLine");
        this.ctx = new LayoutContext(fmt, printer, this);
        this.methodChainFormatter = new MethodChainFormatter(ctx);
        this.binaryExprFormatter = new BinaryExprFormatter(ctx);
        this.argumentListFormatter = new ArgumentListFormatter(ctx, fmt, methodChainFormatter);
        this.typeClauseFormatter = new TypeClauseFormatter(ctx, fmt);
        this.declarationFormatter =
                new DeclarationFormatter(ctx, fmt, argumentListFormatter, typeClauseFormatter);
        this.stringLiteralFormatter = new StringLiteralFormatter(ctx);
        this.arrayInitializerFormatter = new ArrayInitializerFormatter(ctx, argumentListFormatter);
    }

    @Override
    public void visit(CompilationUnit n, Void arg) {
        CommentUtils.collectStatementSemicolonComments(n);
        CommentUtils.normaliseInitializerPrefixCommentOwners(n);
        CommentUtils.normaliseAnonymousBodyCommentOwners(n);
        CommentUtils.normaliseCallCommentOwners(n);
        CommentUtils.normaliseEmptyFormalParameterComments(n);
        CommentUtils.normaliseAnnotationCommentOwners(n);
        CommentUtils.normaliseFinalSwitchEntryComments(n);
        CommentUtils.normaliseEnclosedExpressionSuffixComments(n);
        CommentUtils.normaliseOperatorAndIfCommentOwners(n);
        inlineBlockComments.collect(n);
        super.visit(n, arg);
    }

    @Override
    public void visit(SimpleName n, Void arg) {
        inlineBlockComments.printBefore(n, printer);
        super.visit(n, arg);
        inlineBlockComments.printAfter(n, printer);
    }

    @Override
    public void visit(ExpressionStmt n, Void arg) {
        List<Comment> trailing = prepareSemicolonSuffix(n, arg);
        ctx.accept(n.getExpression(), arg);
        printStatementEndingComments(n);
        printer.print(";");
        printTrailingComments(trailing);
    }

    @Override
    public void visit(ReturnStmt n, Void arg) {
        List<Comment> trailing = prepareSemicolonSuffix(n, arg);
        printer.print("return");
        n.getExpression().ifPresent(expression -> {
            printer.print(" ");
            ctx.accept(expression, arg);
        });
        printStatementEndingComments(n);
        printer.print(";");
        printTrailingComments(trailing);
    }

    @Override
    public void visit(ThrowStmt n, Void arg) {
        List<Comment> trailing = prepareSemicolonSuffix(n, arg);
        printer.print("throw ");
        ctx.accept(n.getExpression(), arg);
        printStatementEndingComments(n);
        printer.print(";");
        printTrailingComments(trailing);
    }

    @Override
    public void visit(ExplicitConstructorInvocationStmt n, Void arg) {
        List<Comment> trailing = prepareSemicolonSuffix(n, arg);
        super.visit(n, arg);
        printTrailingComments(trailing);
    }

    private List<Comment> prepareSemicolonSuffix(Node node, Void arg) {
        List<Comment> trailing = CommentUtils.takeTrailingComments(node);
        printOrphanCommentsBeforeThisChildNode(node);
        printComment(node.getComment(), arg);
        node.removeComment();
        boolean arrow = node.getParentNode().orElse(null) instanceof SwitchEntry entry
                && entry.getType() != SwitchEntry.Type.STATEMENT_GROUP;
        if (arrow || CommentUtils.hasCommentInside(node) || trailing.stream().anyMatch(BlockComment.class::isInstance)) {
            return trailing;
        }
        for (Comment comment : trailing) {
            printComment(Optional.of(comment), arg);
        }
        return List.of();
    }

    private void printStatementEndingComments(Node statement) {
        if (!statement.getOrphanComments().isEmpty()) {
            printer.println();
            printOrphanCommentsEnding(statement);
        }
        printCapturedStatementEndingComments(statement);
    }

    private void printCapturedStatementEndingComments(Node node) {
        List<Comment> ending = CommentUtils.takeStatementEndingComments(node);
        if (!ending.isEmpty()) {
            Position leftEnd = CommentUtils.previousCodeToken(ending.get(0).getTokenRange().orElseThrow().getBegin())
                    .orElseThrow().getRange().orElseThrow().end;
            printOperatorComments(ending, leftEnd);
        }
    }

    @Override
    public void visit(FieldDeclaration n, Void arg) {
        List<Comment> trailing = CommentUtils.takeTrailingComments(n);
        boolean leading = trailing.size() == 1 && trailing.get(0) instanceof LineComment
                && !CommentUtils.hasCommentInside(n) && n.getComment().isEmpty();
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        n.removeComment();
        if (leading) {
            for (Comment comment : trailing) {
                printComment(Optional.of(comment), arg);
            }
        }
        super.visit(n, arg);
        if (!leading) {
            printTrailingComments(trailing);
        }
    }

    private void printTrailingComments(List<Comment> comments) {
        if (getOption(ConfigOption.PRINT_COMMENTS).isEmpty()) {
            return;
        }
        for (Comment comment : comments) {
            printer.print(" ");
            printer.print(comment.getHeader());
            printer.print(comment instanceof LineComment
                    ? comment.getContent().stripTrailing() : comment.getContent());
            printer.print(comment.getFooter());
        }
    }

    void doPrintInlineComment(Comment comment) {
        printTrailingComments(List.of(comment));
    }

    boolean printBeforeClosingParenComments(Node owner) {
        List<Comment> comments = CommentUtils.takeBeforeClosingParenComments(owner);
        if (comments.isEmpty()) {
            return false;
        }
        Comment first = comments.get(0);
        JavaToken left = CommentUtils.previousCodeToken(first.getTokenRange().orElseThrow().getBegin())
                .orElseThrow();
        String separator = left.getText().equals("(") && first instanceof BlockComment ? "" : " ";
        return printOperatorComments(comments, left.getRange().orElseThrow().end, false, separator);
    }

    /** Prints a source gap after its left token, retaining line-comment attachment. */
    boolean printOperatorComments(List<Comment> comments, Position leftEnd) {
        return printOperatorComments(comments, leftEnd, true, " ");
    }

    boolean printOperatorComments(
            List<Comment> comments, Position leftEnd, boolean continueExpression, String firstSeparator) {
        if (comments.isEmpty() || getOption(ConfigOption.PRINT_COMMENTS).isEmpty()) {
            return false;
        }
        boolean endedLine = false;
        String separator = firstSeparator;
        for (Comment comment : comments) {
            boolean ownLine = comment.getBegin().orElseThrow().line > leftEnd.line;
            if (ownLine || endedLine) {
                if (!endedLine) {
                    printer.println();
                }
                ctx.printCont();
                separator = "";
            }
            if (comment instanceof MarkdownComment) {
                printer.print(separator);
                printComment(Optional.of(comment), null);
                endedLine = true;
            } else {
                printer.print(separator + comment.getHeader());
                printer.print(comment instanceof LineComment
                        ? comment.getContent().stripTrailing() : comment.getContent());
                printer.print(comment.getFooter());
                endedLine = comment instanceof LineComment;
                if (endedLine) {
                    printer.println();
                }
            }
            leftEnd = comment.getEnd().orElseThrow();
            separator = " ";
        }
        if (endedLine && continueExpression) {
            ctx.printCont();
        }
        return endedLine;
    }

    @Override
    public void visit(MemberValuePair n, Void arg) {
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        n.getName().accept(this, arg);
        printer.print(" = ");
        ctx.accept(n.getValue(), arg);
    }

    // ── bridge methods for LayoutContext ───────────────────────────────────────
    void printExpressionBoundaryComments(Node node, Void arg) {
        printExpressionBoundaryComments(CommentUtils.takeExpressionBoundaryComments(node), arg);
    }

    private void printExpressionBoundaryComments(List<Comment> comments, Void arg) {
        if (comments.isEmpty()) {
            return;
        }
        boolean atContinuation = continuationLineStartLine == printer.getCursor().line
                && continuationLineStartColumn == printer.getCursor().column;
        if (printer.getCursor().column > 0 && !atContinuation) {
            printer.println();
        }
        for (Comment comment : comments) {
            if (!atContinuation) {
                ctx.printCont();
            }
            printComment(Optional.of(comment), arg);
            atContinuation = false;
        }
        ctx.printCont();
    }

    @Override
    public void visit(AssignExpr n, Void arg) {
        List<Comment> boundary = CommentUtils.takeExpressionBoundaryComments(n.getValue());
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        ctx.accept(n.getTarget(), arg);
        boolean spaced = getOption(ConfigOption.SPACE_AROUND_OPERATORS).isPresent();
        if (spaced) {
            printer.print(" ");
        }
        printer.print(n.getOperator().asString());
        if (boundary.isEmpty()) {
            if (spaced) {
                printer.print(" ");
            }
        } else {
            printExpressionBoundaryComments(boundary, arg);
        }
        ctx.accept(n.getValue(), arg);
    }

    // DefaultPrettyPrinterVisitor keeps useful helpers (modifiers, type args, arguments) as protected;
    // delegates in other packages cannot call them, so we re-expose a minimal surface here.

    /** Pushes two logical indent levels for a wrapped {@code (...)} list body (R3). */
    void enterWrappedDelimitedListScope() {
        if (continuationLineStartColumn >= 0
                && continuationLineStartLine == printer.getCursor().line) {
            int target = continuationLineStartColumn + fmt.continuationIndentSize();
            try {
                printer.indentWithAlignTo(target);
                printer.indentWithAlignTo(target);
            } catch (IllegalStateException ex) {
                printer.indent();
                printer.indent();
            }
            continuationLineStartColumn = -1;
            continuationLineStartLine = -1;
        } else {
            printer.indent();
            printer.indent();
        }
        wrappedDelimitedListScopeDepth++;
    }

    /** Pops {@link #enterWrappedDelimitedListScope()}. */
    void exitWrappedDelimitedListScope() {
        wrappedDelimitedListScopeDepth--;
        printer.unindent();
        printer.unindent();
    }

    boolean isWrappedDelimitedListScopeActive() {
        return wrappedDelimitedListScopeDepth > 0;
    }

    void markContinuationLineStartColumn(int column) {
        continuationLineStartColumn = column;
        continuationLineStartLine = printer.getCursor().line;
    }

    void doPrintComment(Optional<Comment> comment, Void arg) {
        printComment(comment, arg);
    }

    @SuppressWarnings("unchecked")
    void doPrintModifiers(NodeList<?> modifiers) {
        printModifiers((NodeList<com.github.javaparser.ast.Modifier>) modifiers);
    }

    void doPrintMemberAnnotations(Collection<AnnotationExpr> annotations, Void arg) {
        for (AnnotationExpr annotation : annotations) {
            ctx.accept(annotation, arg);
            if (ctx.column() > 0) {
                printer.println();
            }
        }
    }

    @Override
    protected void printMemberAnnotations(NodeList<AnnotationExpr> annotations, Void arg) {
        doPrintMemberAnnotations(annotations, arg);
    }

    @Override
    protected void printAnnotations(NodeList<AnnotationExpr> annotations, boolean prefixWithSpace, Void arg) {
        if (annotations.isEmpty()) {
            return;
        }
        if (prefixWithSpace) {
            printer.print(" ");
        }
        for (AnnotationExpr annotation : annotations) {
            ctx.accept(annotation, arg);
            if (ctx.column() == 0) {
                ctx.printCont();
            } else {
                printer.print(" ");
            }
        }
    }

    void printAnnotationSuffixComments(AnnotationExpr annotation, Void arg) {
        for (Comment comment : CommentUtils.takeAnnotationSuffixComments(annotation)) {
            boolean inline = comment.getRange().isPresent() && annotation.getEnd().isPresent()
                    && comment.getRange().orElseThrow().begin.line == annotation.getEnd().orElseThrow().line
                    && comment.getRange().orElseThrow().begin.line == comment.getRange().orElseThrow().end.line
                    && ctx.column() > 0;
            if (inline) {
                doPrintInlineComment(comment);
                if (comment instanceof LineComment) {
                    printer.println();
                }
            } else {
                if (ctx.column() > 0) {
                    printer.println();
                }
                printComment(Optional.of(comment), arg);
            }
        }
    }

    @Override
    protected void printModifiers(NodeList<Modifier> modifiers) {
        if (!modifiers.isEmpty()) {
            for (Comment comment : CommentUtils.takeCommentsBeforeModifier(modifiers.get(0))) {
                printComment(Optional.of(comment), null);
            }
            printOrphanCommentsBeforeThisChildNode(modifiers.get(0));
        }
        super.printModifiers(modifiers);
    }

    void doPrintAnnotations(NodeList<AnnotationExpr> annotations, boolean lineBreaks, Void arg) {
        printAnnotations(annotations, lineBreaks, arg);
    }

    void doPrintTypeArgs(com.github.javaparser.ast.nodeTypes.NodeWithTypeArguments<?> node, Void arg) {
        printTypeArgs(node, arg);
    }

    <T extends Expression> void doPrintArguments(NodeList<T> args, Void arg) {
        printArguments(args, arg);
    }

    void doPrintMembers(NodeList<BodyDeclaration<?>> members, Void arg) {
        printMembers(members, arg);
    }

    void doPrintCompactClassMembers(NodeList<BodyDeclaration<?>> members, Void arg) {
        printCompactClassMembers(members, arg);
    }

    void doPrintOrphanCommentsEnding(Node n) {
        printOrphanCommentsEnding(n);
    }

    /**
     * Like the superclass, but removes orphan comments after printing so they are not still attached
     * to the parent when the AST is re-parsed and printed again (otherwise trailing line comments in
     * constructs like {@code @SuppressWarnings({ ... })} multiply on each format pass).
     *
     * <p>R1 + R10: duplicate orphan emission breaks idempotency; removal keeps comment placement stable
     * across {@code format(format(x))}.
     */
    @Override
    protected void printOrphanCommentsEnding(final Node node) {
        if (!getOption(ConfigOption.PRINT_COMMENTS).isPresent()) {
            return;
        }
        // Fast path: trailing comments inside a node only show up via orphan comments. When the node
        // has no orphan comments at all, the sorted-children walk would find nothing — skip the
        // ArrayList allocation and the position sort entirely. This dominates pretty-printing time
        // for comment-light Java code.
        if (node.getOrphanComments().isEmpty()) {
            return;
        }
        List<Node> everything = new ArrayList<>(node.getChildNodes());
        PositionUtils.sortByBeginPosition(everything);
        if (everything.isEmpty()) {
            return;
        }
        int commentsAtEnd = 0;
        boolean findingComments = true;
        while (findingComments && commentsAtEnd < everything.size()) {
            Node last = everything.get(everything.size() - 1 - commentsAtEnd);
            findingComments = (last instanceof Comment);
            if (findingComments) {
                commentsAtEnd++;
            }
        }
        for (int i = 0; i < commentsAtEnd; i++) {
            Node c = everything.get(everything.size() - commentsAtEnd + i);
            c.accept(this, null);
            if (c instanceof Comment comment && comment.isOrphan()) {
                CommentUtils.removeOrphanCommentByIdentity(node, comment);
            }
        }
    }

    /**
     * Dispatch to JavaParser's stock printer for nodes we sometimes need without re-entering custom
     * overrides (e.g. {@link MethodChainFormatter} falling back for odd scopes). Only {@link BinaryExpr}
     * and {@link MethodCallExpr} are supported — any other type throws so callers never get silent
     * empty output; other node kinds should use {@code accept(this, arg)}.
     */
    void defaultVisit(Node node, Void arg) {
        if (node instanceof BinaryExpr n) {
            printOrphanCommentsBeforeThisChildNode(n);
            printComment(n.getComment(), arg);
            ctx.accept(n.getLeft(), arg);
            boolean spaced = getOption(ConfigOption.SPACE_AROUND_OPERATORS).isPresent();
            if (spaced) {
                printer.print(" ");
            }
            printer.print(n.getOperator().asString());
            if (spaced) {
                printer.print(" ");
            }
            ctx.accept(n.getRight(), arg);
        } else if (node instanceof MethodCallExpr n) {
            super.visit(n, arg);
        } else {
            throw new IllegalArgumentException(
                    "defaultVisit supports only BinaryExpr and MethodCallExpr, got: "
                            + node.getClass().getName());
        }
    }

    /**
     * Overrides the default to {@link Comment#remove() remove} each orphan comment from the AST
     * after it is printed. Without removal, the same orphan stays in the parent's children and
     * orphan-comment lists and can be re-discovered by later printing passes (e.g.
     * {@link DeclarationFormatter#drainOrphanCommentsBeforeFirstBodyElement} or
     * {@link #printOrphanCommentsEnding}),
     * causing comment duplication that prevents idempotent formatting.
     *
     * <p>R1 + R10: JavaParser keeps orphan {@link Comment} nodes as children of the parent statement;
     * we print them in source order then strip orphans so a later pass cannot print them twice.
     */
    @Override
    protected void printOrphanCommentsBeforeThisChildNode(final Node node) {
        if (node instanceof Comment) {
            return;
        }
        @Nullable Node parent = node.getParentNode().orElse(null);
        if (parent == null) {
            return;
        }
        // Fast path: orphan comments are the only source of {@code Comment} instances in
        // {@code parent.getChildNodes()} (owned comments live on their owners, not on the parent).
        // When the parent has no orphan comments, the sort-and-scan below would always find nothing —
        // skipping the ArrayList allocation and {@link PositionUtils#sortByBeginPosition} call here is
        // the single biggest pretty-printing speedup for comment-light Java sources, because this
        // override runs at the start of nearly every {@code visit} method.
        if (parent.getOrphanComments().isEmpty()) {
            return;
        }
        List<Node> everything = new ArrayList<>(parent.getChildNodes());
        PositionUtils.sortByBeginPosition(everything);
        int positionOfTheChild = -1;
        for (int i = 0; i < everything.size(); i++) {
            // Reference equality intentional: AST nodes are identity-compared. {@link Node#equals} is
            // a deep structural compare (EqualsVisitor) — using it here would walk every comment's
            // subtree, blowing up this hot loop.
            @SuppressWarnings({"ReferenceEquality", "PMD.CompareObjectsWithEquals"})
            boolean isTarget = everything.get(i) == node;
            if (isTarget) {
                positionOfTheChild = i;
                break;
            }
        }
        if (positionOfTheChild == -1) {
            return;
        }
        int positionOfPreviousChild = -1;
        for (int i = positionOfTheChild - 1; i >= 0 && positionOfPreviousChild == -1; i--) {
            if (!(everything.get(i) instanceof Comment)) {
                positionOfPreviousChild = i;
            }
        }
        List<Comment> toPrint = new ArrayList<>();
        for (int i = positionOfPreviousChild + 1; i < positionOfTheChild; i++) {
            if (everything.get(i) instanceof Comment c) {
                toPrint.add(c);
            }
        }
        boolean keepContinuationAfterOrphanComment =
                isAnnotationArrayValueContext(parent)
                        || isTryResourceContext(parent, node);
        for (Comment c : toPrint) {
            if (keepContinuationAfterOrphanComment && c instanceof BlockComment blockComment) {
                printNormalizedAnnotationArrayBlockComment(blockComment);
            } else {
                c.accept(this, null);
            }
            if (keepContinuationAfterOrphanComment) {
                ctx.printCont();
            }
            if (c.isOrphan()) {
                CommentUtils.removeOrphanCommentByIdentity(parent, c);
            }
        }
    }

    private static boolean isAnnotationArrayValueContext(Node parent) {
        if (!(parent instanceof ArrayInitializerExpr)) {
            return false;
        }
        return parent.getParentNode()
                .map(ancestor -> ancestor instanceof MemberValuePair || ancestor instanceof SingleMemberAnnotationExpr)
                .orElse(false);
    }

    private static boolean isTryResourceContext(Node parent, Node node) {
        if (!(parent instanceof TryStmt tryStmt) || !(node instanceof Expression expression)) {
            return false;
        }
        return tryStmt.getResources().contains(expression);
    }

    private void printNormalizedAnnotationArrayBlockComment(BlockComment blockComment) {
        String[] lines = blockComment.getContent().split("\\R", -1);
        printer.print("/*");
        printer.println();
        for (int i = 0; i < lines.length; i++) {
            String normalized = lines[i].stripLeading();
            if (normalized.isEmpty() && i == lines.length - 1) {
                continue;
            }
            if (normalized.isEmpty()) {
                printer.print(" *");
            } else if (normalized.startsWith("*")) {
                printer.print(" " + normalized);
            } else {
                printer.print(" * " + normalized);
            }
            printer.println();
        }
        printer.print(" */");
    }

    @Override
    protected void printMembers(NodeList<BodyDeclaration<?>> members, Void arg) {
        @Nullable BodyDeclaration<?> prev = null;
        for (BodyDeclaration<?> member : members) {
            if (prev != null) {
                printer.println();
                // R9: keep one visual separator between member declarations, but keep field groups compact.
                if (!(prev instanceof FieldDeclaration && member instanceof FieldDeclaration)) {
                    printer.println();
                }
            }
            member.accept(this, arg);
            prev = member;
        }
        printer.println();
        members.getParentNode().filter(ObjectCreationExpr.class::isInstance)
                .map(ObjectCreationExpr.class::cast)
                .ifPresent(creation -> {
                    for (Comment comment : CommentUtils.takeAnonymousBodyEndingComments(creation)) {
                        printComment(Optional.of(comment), arg);
                    }
                });
    }

    @Override
    public void visit(BlockStmt n, Void arg) {
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        printer.println("{");
        if (n.getStatements() != null) {
            printer.indent();
            // Precompute once per block visit: each statement-pair check below would otherwise
            // re-walk the entire block subtree to collect comments (O(N²) per block).
            List<Comment> containedComments = null;
            @Nullable Statement prev = null;
            for (Statement s : n.getStatements()) {
                // R9 + R10: preserve intentional blank lines, but do not manufacture spacing around
                // comments that are already emitted before the next statement.
                if (prev != null && prev.getRange().isPresent() && s.getRange().isPresent()) {
                    int prevEnd = prev.getRange().get().end.line;
                    int curStart = s.getRange().get().begin.line;
                    if (curStart > prevEnd + 1) {
                        if (containedComments == null) {
                            containedComments = n.getAllContainedComments();
                        }
                        boolean hasInterveningComment =
                                CommentUtils.hasCommentBetweenStatements(containedComments, prev, s);
                        boolean currentStatementPrintsCommentBeforeCode =
                                CommentUtils.hasLineOrBlockCommentPrintedBeforeNode(s);
                        if (!hasInterveningComment
                                && !currentStatementPrintsCommentBeforeCode) {
                            printer.println();
                        }
                    }
                }
                s.accept(this, arg);
                printer.println();
                prev = s;
            }
        }
        printOrphanCommentsEnding(n);
        printer.unindent();
        printer.print("}");
    }

    @Override
    public void visit(IfStmt n, Void arg) {
        List<Comment> suffix = CommentUtils.takeOperatorSuffix(n);
        var branchComments = CommentUtils.takeElseBranchComments(n);
        if (suffix.isEmpty() && !CommentUtils.hasBeforeClosingParenComments(n) && branchComments.isEmpty()) {
            super.visit(n, arg);
            return;
        }
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        printer.print("if (");
        ctx.accept(n.getCondition(), arg);
        printBeforeClosingParenComments(n);
        printer.print(")");
        Position closer = CommentUtils.nextCodeToken(n.getCondition().getTokenRange().orElseThrow().getEnd())
                .flatMap(JavaToken::getRange).map(range -> range.end).orElseThrow();
        if (!printOperatorComments(suffix, closer, false, " ")) {
            printer.print(" ");
        }
        n.getThenStmt().accept(this, arg);
        n.getElseStmt().ifPresent(statement -> {
            if (branchComments.isPresent()) {
                printElseHeader(n.getThenStmt().getEnd().orElseThrow(), branchComments.orElseThrow(), arg);
            } else {
                printer.print(" else ");
            }
            statement.accept(this, arg);
        });
    }

    private void printElseHeader(Position thenEnd, CommentUtils.ElseBranchComments comments, Void arg) {
        List<Comment> before = comments.before;
        int trailing = 0;
        while (trailing < before.size() && before.get(trailing).getBegin().orElseThrow().line == thenEnd.line) {
            trailing++;
        }
        boolean endedLine = printOperatorComments(before.subList(0, trailing), thenEnd, false, " ");
        if (trailing < before.size()) {
            if (!endedLine) {
                printer.println();
            }
            before.subList(trailing, before.size()).forEach(comment -> printComment(Optional.of(comment), arg));
            endedLine = true;
        }

        Position keyword = comments.keyword;
        List<Comment> after = comments.after;
        // Move line-breaking labels before the keyword so the branch starts with "else if" or "else {".
        boolean moveAfter = after.stream().anyMatch(comment -> comment instanceof LineComment
                || comment instanceof MarkdownComment || comment.getEnd().orElseThrow().line != keyword.line);
        boolean keywordStartsNewLine = !before.isEmpty()
                && before.get(before.size() - 1).getEnd().orElseThrow().line < keyword.line;
        if (!endedLine && (moveAfter || keywordStartsNewLine)) {
            printer.println();
            endedLine = true;
        }
        if (moveAfter) {
            after.forEach(comment -> printComment(Optional.of(comment), arg));
        }
        printer.print(endedLine ? "else" : " else");
        if (!moveAfter) {
            printOperatorComments(after, keyword, false, " ");
        }
        printer.print(" ");
    }

    @Override
    public void visit(ForStmt n, Void arg) {
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        // R4: switch between flat vs wrapped header based on a one-line width estimate.
        boolean headerWrap = forStmtHeaderNeedsWrap(n);
        printer.print("for (");
        if (headerWrap) {
            if (fmt.wrapStyle() == WrapStyle.WIDE) {
                printForStmtHeaderWrappedWide(n, arg);
            } else {
                printForStmtHeaderWrappedBalanced(n, arg);
            }
        } else {
            printForStmtHeaderUnwrapped(n, arg);
        }
        printer.print(") ");
        n.getBody().accept(this, arg);
    }

    @Override
    public void visit(ForEachStmt n, Void arg) {
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        // R4: wrap long for-each headers; wrapped iterable starts on a continuation line.
        boolean headerWrap = forEachHeaderNeedsWrap(n);
        printer.print("for (");
        n.getVariable().accept(this, arg);
        if (headerWrap) {
            printer.print(" :");
            printer.println();
            ctx.printCont();
            n.getIterable().accept(this, arg);
        } else {
            printer.print(" : ");
            n.getIterable().accept(this, arg);
        }
        printer.print(") ");
        n.getBody().accept(this, arg);
    }

    @Override
    public void visit(TryStmt n, Void arg) {
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        // try-with-resources: each resource is a full statement; R3 continuation lines after ';'.
        // R4: wrap when the header exceeds line length (multi-resource is common to wrap).
        // R8: optional ')' on its own line for multi-resource headers (mirrors wrapped arg lists).
        printer.print("try ");
        if (!n.getResources().isEmpty()) {
            printer.print("(");
            Iterator<Expression> resources = n.getResources().iterator();
            boolean first = true;
            while (resources.hasNext()) {
                Expression resource = resources.next();
                if (first && CommentUtils.hasLeadingLineOrBlockComment(resource)) {
                    printer.println();
                    ctx.printCont();
                }
                if (CommentUtils.hasLeadingLineOrBlockComment(resource) && resource.getComment().isPresent()) {
                    printComment(resource.getComment(), arg);
                    ctx.printCont();
                    // Disposable clone for comment-free print: no AST parent; ancestor layout may differ (#29).
                    Expression resourceWithoutLeadingComment = resource.clone();
                    resourceWithoutLeadingComment.removeComment();
                    for (Comment nestedComment : new ArrayList<>(resourceWithoutLeadingComment.getAllContainedComments())) {
                        nestedComment.remove();
                    }
                    resourceWithoutLeadingComment.accept(this, arg);
                } else {
                    resource.accept(this, arg);
                }
                first = false;
                if (resources.hasNext()) {
                    printer.print(";");
                    printer.println();
                    ctx.printCont();
                }
            }
            if (fmt.closingParenOnNewLine() && n.getResources().size() > 1) {
                printer.println();
            }
            printer.print(") ");
        }
        n.getTryBlock().accept(this, arg);
        for (CatchClause c : n.getCatchClauses()) {
            c.accept(this, arg);
        }
        if (n.getFinallyBlock().isPresent()) {
            printer.print(" finally ");
            n.getFinallyBlock().get().accept(this, arg);
        }
    }

    private boolean forStmtHeaderNeedsWrap(ForStmt n) {
        return ctx.column() + FOR_LOOP_OPEN_PREFIX_WIDTH + forStmtHeaderInnerFlatWidth(n) + FOR_LOOP_HEADER_CLOSING_PAREN_WIDTH
                > fmt.lineLength();
    }

    private int forStmtHeaderInnerFlatWidth(ForStmt n) {
        int w = 0;
        boolean first = true;
        if (n.getInitialization() != null) {
            for (Expression e : n.getInitialization()) {
                if (!first) {
                    w += 2;
                }
                first = false;
                w += WidthMeasurer.flatWidth(e, fmt);
            }
        }
        w += 2; // "; "
        if (n.getCompare().isPresent()) {
            w += WidthMeasurer.flatWidth(n.getCompare().get(), fmt);
        }
        w += 2; // "; "
        first = true;
        if (n.getUpdate() != null) {
            for (Expression e : n.getUpdate()) {
                if (!first) {
                    w += 2;
                }
                first = false;
                w += WidthMeasurer.flatWidth(e, fmt);
            }
        }
        return w;
    }

    private void printForStmtHeaderUnwrapped(ForStmt n, Void arg) {
        if (n.getInitialization() != null) {
            for (Iterator<Expression> i = n.getInitialization().iterator(); i.hasNext(); ) {
                i.next().accept(this, arg);
                if (i.hasNext()) {
                    printer.print(", ");
                }
            }
        }
        printer.print("; ");
        if (n.getCompare().isPresent()) {
            n.getCompare().get().accept(this, arg);
        }
        printer.print("; ");
        if (n.getUpdate() != null) {
            for (Iterator<Expression> i = n.getUpdate().iterator(); i.hasNext(); ) {
                i.next().accept(this, arg);
                if (i.hasNext()) {
                    printer.print(", ");
                }
            }
        }
    }

    // R3: each wrapped header part starts at continuation column (2 * indentSize from block start).
    private void printForStmtHeaderWrappedBalanced(ForStmt n, Void arg) {
        printer.println();
        ctx.printCont();
        if (n.getInitialization() != null) {
            for (Iterator<Expression> i = n.getInitialization().iterator(); i.hasNext(); ) {
                i.next().accept(this, arg);
                if (i.hasNext()) {
                    printer.print(", ");
                }
            }
        }
        printer.print(";");
        printer.println();
        ctx.printCont();
        if (n.getCompare().isPresent()) {
            n.getCompare().get().accept(this, arg);
        }
        printer.print(";");
        printer.println();
        ctx.printCont();
        if (n.getUpdate() != null) {
            for (Iterator<Expression> i = n.getUpdate().iterator(); i.hasNext(); ) {
                i.next().accept(this, arg);
                if (i.hasNext()) {
                    printer.print(", ");
                }
            }
        }
    }

    // R5: WIDE and BALANCED use the same for-loop header shape here (one clause per line when wrapped).
    private void printForStmtHeaderWrappedWide(ForStmt n, Void arg) {
        printForStmtHeaderWrappedBalanced(n, arg);
    }

    private boolean forEachHeaderNeedsWrap(ForEachStmt n) {
        int oneLineWidth = FOR_LOOP_OPEN_PREFIX_WIDTH
                + WidthMeasurer.sourceWidth(n.getVariable())
                + FOR_EACH_INLINE_SEPARATOR_WIDTH
                + WidthMeasurer.flatWidth(n.getIterable(), fmt)
                + FOR_LOOP_HEADER_CLOSING_PAREN_WIDTH;
        return ctx.column() + oneLineWidth > fmt.lineLength();
    }

    @Override
    protected void printTypeParameters(NodeList<TypeParameter> typeParameters, Void arg) {
        argumentListFormatter.printTypeParameters(typeParameters, arg);
    }

    // Type arguments: comma-separated list in angle brackets. R4 width check; R5 WIDE vs BALANCED/NARROW
    // shape; R3 printCont for continuation lines.
    @Override
    public void visit(ClassOrInterfaceType n, Void arg) {
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        if (n.getScope().isPresent()) {
            n.getScope().get().accept(this, arg);
            printer.print(".");
        }
        printAnnotations(n.getAnnotations(), false, arg);
        n.getName().accept(this, arg);
        if (n.isUsingDiamondOperator()) {
            printer.print("<>");
            return;
        }
        if (n.getTypeArguments().isEmpty()) {
            return;
        }
        NodeList<Type> args = n.getTypeArguments().get();
        if (isNullOrEmpty(args)) {
            return;
        }
        if (args.size() == SINGLE_ITEM_COUNT) {
            printer.print("<");
            args.get(0).accept(this, arg);
            printer.print(">");
            return;
        }
        if (!argumentListFormatter.typeArgumentsNeedWrap(args)) {
            printer.print("<");
            for (Iterator<Type> i = args.iterator(); i.hasNext(); ) {
                i.next().accept(this, arg);
                if (i.hasNext()) {
                    printer.print(", ");
                }
            }
            printer.print(">");
            return;
        }
        printer.print("<");
        if (fmt.wrapStyle() == WrapStyle.WIDE) {
            boolean first = true;
            for (Type t : args) {
                int need = WidthMeasurer.sourceWidth(t) + (first ? 0 : 2);
                if (first && ctx.column() + need > fmt.lineLength()) {
                    printer.println();
                    ctx.printCont();
                } else if (!first && ctx.column() + need > fmt.lineLength()) {
                    printer.print(",");
                    printer.println();
                    ctx.printCont();
                } else if (!first) {
                    printer.print(", ");
                }
                t.accept(this, arg);
                first = false;
            }
        } else {
            for (Iterator<Type> i = args.iterator(); i.hasNext(); ) {
                printer.println();
                ctx.printCont();
                i.next().accept(this, arg);
                if (i.hasNext()) {
                    printer.print(",");
                }
            }
        }
        printer.print(">");
    }

    // R10: if the member value has a leading line/block comment, break before it so the comment stays
    // next to the value (not glued to '@Name(').
    @Override
    public void visit(SingleMemberAnnotationExpr n, Void arg) {
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        printer.print("@");
        n.getName().accept(this, arg);
        printer.print("(");
        boolean leadingComment = CommentUtils.hasLeadingLineOrBlockComment(n.getMemberValue());
        if (leadingComment) {
            printer.println();
            ctx.printCont();
        } else if (annotationValuesNeedWrap(List.of(n.getMemberValue()))) {
            printWrappedAnnotationValues(n, List.of(n.getMemberValue()), arg);
            return;
        }
        ctx.accept(n.getMemberValue(), arg);
        boolean endedLine = printBeforeClosingParenComments(n);
        if (leadingComment) {
            if (!endedLine) {
                printer.println();
            }
            ctx.printCont();
        }
        printer.print(")");
    }

    // R10: any MemberValuePair with a line/block comment forces one pair per line at continuation depth.
    @Override
    public void visit(NormalAnnotationExpr n, Void arg) {
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        printer.print("@");
        n.getName().accept(this, arg);
        NodeList<MemberValuePair> pairs = n.getPairs();
        if (pairs.isEmpty()) {
            return;
        }
        printer.print("(");
        boolean hasCommentedPair = pairs.stream().anyMatch(CommentUtils::hasLineOrBlockComment);
        // Wrap the pair list before splitting any string literals that still overflow.
        if (!hasCommentedPair && annotationValuesNeedWrap(pairs)) {
            printWrappedAnnotationValues(n, pairs, arg);
            return;
        }
        for (Iterator<MemberValuePair> i = pairs.iterator(); i.hasNext(); ) {
            if (hasCommentedPair) {
                printer.println();
                ctx.printCont();
            }
            i.next().accept(this, arg);
            if (i.hasNext()) {
                printer.print(hasCommentedPair ? "," : ", ");
            }
        }
        boolean endedLine = printBeforeClosingParenComments(n);
        if (hasCommentedPair) {
            if (!endedLine) {
                printer.println();
            }
            ctx.printCont();
        }
        printer.print(")");
    }

    // R4: an annotation's value list is wrapped at its own delimiters before any string literal inside it
    // is split into '+'-joined chunks. A lone array-initializer or nested-annotation value keeps hugging
    // the opening parenthesis, as it does for its own wrapped layout.
    private boolean annotationValuesNeedWrap(List<? extends Node> values) {
        if (values.size() == SINGLE_ITEM_COUNT && hugsAnnotationParen(values.get(0))) {
            return false;
        }
        int width = ctx.column() + 1;
        for (Node value : values) {
            width += WidthMeasurer.flatWidth(value, fmt);
        }
        width += (values.size() - 1) * 2;
        return width > fmt.lineLength();
    }

    private static boolean hugsAnnotationParen(Node value) {
        Node inner = value instanceof MemberValuePair pair ? pair.getValue() : value;
        return inner instanceof ArrayInitializerExpr || inner instanceof AnnotationExpr;
    }

    // R5: wide packs values greedily; balanced/narrow put one value per continuation line. R8: ')' placement
    // follows closingParenOnNewLine like other wrapped delimited lists.
    private void printWrappedAnnotationValues(AnnotationExpr annotation, List<? extends Node> values, Void arg) {
        boolean endedLine;
        boolean wide = fmt.wrapStyle() == WrapStyle.WIDE;
        try (LayoutContext.SilentCloseable ignored = ctx.wrappedDelimitedListScope(true)) {
            startWrappedAnnotationValueLine();
            int count = values.size();
            for (int index = 0; index < count; index++) {
                Node value = values.get(index);
                if (index > 0) {
                    // R5/R8: a non-final value may be followed by ',', and the last value by ')' when
                    // that ')' stays on this line. The last value reserves nothing when ')' is on its own line.
                    boolean last = index == count - 1;
                    int trailingWidth = last && fmt.closingParenOnNewLine() ? 0 : 1;
                    boolean fits =
                            wide
                                    && ctx.column()
                                                    + 2
                                                    + WidthMeasurer.flatWidth(value, fmt)
                                                    + trailingWidth
                                            <= fmt.lineLength();
                    if (fits) {
                        printer.print(", ");
                    } else {
                        printer.print(",");
                        startWrappedAnnotationValueLine();
                    }
                }
                ctx.accept(value, arg);
            }
            endedLine = printBeforeClosingParenComments(annotation);
        }
        if (fmt.closingParenOnNewLine() && !endedLine) {
            printer.println();
        }
        printer.print(")");
    }

    // R4: printCont() is a no-op inside wrappedDelimitedListScope, and SourcePrinter reports column 0
    // after println() until the next print materializes the list indent. A value that starts with a
    // string literal would otherwise be measured against the full line length.
    private void startWrappedAnnotationValueLine() {
        printer.println();
        ctx.printCont();
        printer.print("");
    }

    @Override
    public void visit(MethodCallExpr n, Void arg) {
        // R7: all chain-specific wrapping/indent policy is centralized in MethodChainFormatter.
        methodChainFormatter.format(n, arg);
    }

    @Override
    public void visit(BinaryExpr n, Void arg) {
        // R6 (+ R5): binary/operator-chain wrapping delegates to the shared operator formatter.
        binaryExprFormatter.format(n, arg);
    }

    // Ternary: R4 flat-width test; if wrapped, R6-style continuation with '? ' and ': ' at line start
    // (same left-edge visibility as binary chains). R3 uses printCont for then/else continuations.
    @Override
    public void visit(ConditionalExpr n, Void arg) {
        CommentUtils.ConditionalComments comments = CommentUtils.takeConditionalComments(n);
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        int flat =
                ctx.column()
                        + WidthMeasurer.flatWidth(n.getCondition(), fmt)
                        + TERNARY_OPERATOR_WIDTH
                        + WidthMeasurer.flatWidth(n.getThenExpr(), fmt)
                        + TERNARY_OPERATOR_WIDTH
                        + WidthMeasurer.flatWidth(n.getElseExpr(), fmt);
        if (comments.isEmpty() && flat <= fmt.lineLength()) {
            ctx.accept(n.getCondition(), arg);
            printer.print(" ? ");
            ctx.accept(n.getThenExpr(), arg);
            printer.print(" : ");
            ctx.accept(n.getElseExpr(), arg);
            return;
        }
        ctx.accept(n.getCondition(), arg);
        printConditionalOperator("?", comments.beforeQuestion, n.getCondition(), comments.afterQuestion, n.getThenExpr(), arg);
        printConditionalOperator(":", comments.beforeColon, n.getThenExpr(), comments.afterColon, n.getElseExpr(), arg);
    }

    private void printConditionalOperator(String operator, List<Comment> before, Expression left,
            List<Comment> after, Expression right, Void arg) {
        if (!printOperatorComments(before, left.getEnd().orElseThrow())) {
            printer.println();
            ctx.printCont();
        }
        printer.print(operator);
        Position operatorEnd = right.getTokenRange()
                .flatMap(range -> CommentUtils.previousCodeToken(range.getBegin()))
                .flatMap(JavaToken::getRange)
                .map(range -> range.end).orElseThrow();
        if (!printOperatorComments(after, operatorEnd)) {
            printer.print(" ");
        }
        ctx.accept(right, arg);
    }

    @Override
    protected <T extends Expression> void printArguments(NodeList<T> args, Void arg) {
        int openerLine = printer.getCursor().line;
        boolean nestedOpenersAreColine =
                argumentListOpenerLinesTop >= 0
                        && argumentListOpenerLines[argumentListOpenerLinesTop] == openerLine;
        argumentListOpenerLinesTop++;
        if (argumentListOpenerLinesTop >= argumentListOpenerLines.length) {
            int[] grown = new int[argumentListOpenerLines.length * 2];
            System.arraycopy(argumentListOpenerLines, 0, grown, 0, argumentListOpenerLines.length);
            argumentListOpenerLines = grown;
        }
        argumentListOpenerLines[argumentListOpenerLinesTop] = openerLine;
        printer.print("(");
        boolean wrapped = false;
        boolean trailingLambda = false;
        boolean applyWrappedListIndent = false;
        boolean endingCommentEndedLine = false;
        @Nullable MethodCallExpr methodCall =
                args.getParentNode()
                        .filter(MethodCallExpr.class::isInstance)
                        .map(MethodCallExpr.class::cast)
                        .orElse(null);
        @Nullable Node argumentOwner = args.getParentNode().filter(NodeWithArguments.class::isInstance).orElse(null);
        try {
            if (methodCall != null) {
                inlineBlockComments.printEmptyArguments(methodCall, printer);
            }
            if (!isNullOrEmpty(args)) {
                wrapped = argumentListFormatter.argsNeedWrap(args);
                trailingLambda = wrapped && argumentListFormatter.shouldUseTrailingLambdaLayout(args);
                if (trailingLambda) {
                    // TDR-021: trailing-lambda keeps the lambda header on the call line. The lambda
                    // visitor emits its own multi-line body and the closer follows it inline, so we
                    // skip the wrapped-list indent scope and the closing-paren newline. We also
                    // clear any stale continuationLineStartColumn so a wrapped inner call inside the
                    // lambda body anchors its indent to the surrounding block, not to a leftover
                    // continuation column from an earlier statement.
                    continuationLineStartColumn = -1;
                    continuationLineStartLine = -1;
                    argumentListFormatter.printTrailingLambdaLayout(args, arg);
                } else {
                    // Only push extra printer indents when this list itself uses explicit continuation lines.
                    // A single wrapped expression argument (e.g. new X("""...""".formatted(...))) must not
                    // activate the scope: inner chains/binary continuations still use printCont relative to the
                    // outer call indent.
                    boolean commentedSingleArgument = args.size() == SINGLE_ITEM_COUNT
                            && (CommentUtils.hasLeadingLineOrBlockComment(args.get(0))
                                    || CommentUtils.hasAnyLineOrBlockCommentOnLambda(args.get(0)));
                    // Leading comments force a continuation even when the argument fits within the line length.
                    applyWrappedListIndent = commentedSingleArgument
                            || (wrapped
                                    && (args.size() > SINGLE_ITEM_COUNT
                                            || argumentListFormatter.shouldBreakBeforeSingleWrappedArg(args.get(0))));
                }
            }
            try (LayoutContext.SilentCloseable ignored =
                    ctx.wrappedDelimitedListScope(applyWrappedListIndent)) {
                if (!isNullOrEmpty(args) && !trailingLambda) {
                    argumentListFormatter.printCommaSeparatedExprs(args, arg);
                }
                List<Comment> ending = argumentOwner == null ? List.of() : CommentUtils.takeEndingArgumentComments(argumentOwner);
                if (!ending.isEmpty()) {
                    if (printer.getCursor().column > 0) {
                        printer.println();
                    }
                    int lineBeforeComments = printer.getCursor().line;
                    for (Comment comment : ending) {
                        printComment(Optional.of(comment), arg);
                    }
                    endingCommentEndedLine = printer.getCursor().line > lineBeforeComments;
                }
            }
            // R8: when configured, closing ')' moves to its own line for wrapped argument lists.
            // TDR-016 exception: trailing-lambda layout always closes "})" to match palantir-java-format.
            if (fmt.closingParenOnNewLine() && wrapped && !trailingLambda && !endingCommentEndedLine) {
                if (nestedOpenersAreColine) {
                    if (!compactArgumentCloserRunActive) {
                        printer.println();
                        compactArgumentCloserRunActive = true;
                    }
                } else if (!compactArgumentCloserRunActive) {
                    printer.println();
                }
            }
            printer.print(")");
        } finally {
            argumentListOpenerLinesTop--;
            if (!nestedOpenersAreColine) {
                compactArgumentCloserRunActive = false;
            }
        }
    }

    // Bodies, parameters, and type headers for declarations live in DeclarationFormatter (same rules;
    // keeps this visitor smaller).
    @Override
    public void visit(ConstructorDeclaration n, Void arg) {
        declarationFormatter.formatConstructor(n, arg);
    }

    @Override
    public void visit(MethodDeclaration n, Void arg) {
        declarationFormatter.formatMethod(n, arg);
    }

    @Override
    public void visit(com.github.javaparser.ast.body.RecordDeclaration n, Void arg) {
        declarationFormatter.formatRecord(n, arg);
    }

    @Override
    public void visit(ClassOrInterfaceDeclaration n, Void arg) {
        declarationFormatter.formatClassOrInterface(n, arg);
    }

    // Multi-catch: UnionType; R4/R5 list layout delegated to TypeClauseFormatter.
    @Override
    public void visit(UnionType n, Void arg) {
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        printAnnotations(n.getAnnotations(), true, arg);
        typeClauseFormatter.formatUnionType(n, arg);
    }

    // Assert must stay one statement; R4: break the message to continuation lines, chunk long string
    // messages into literal fragments joined by '+' (still one expression for the parser).
    @Override
    public void visit(AssertStmt n, Void arg) {
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        printer.print("assert ");
        n.getCheck().accept(this, arg);
        if (n.getMessage().isPresent()) {
            printer.print(" : ");
            stringLiteralFormatter.printAssertMessageRespectingMaxLine(n.getMessage().get(), arg);
        }
        printer.print(";");
    }

    void emitChunkedStringLiteral(String raw) {
        stringLiteralFormatter.emitChunkedStringLiteral(raw);
    }

    @Override
    public void visit(EnclosedExpr n, Void arg) {
        if (stringLiteralFormatter.tryFormatLargeStringConcatEnclosed(n, arg)) {
            return;
        }
        super.visit(n, arg);
    }

    @Override
    public void visit(EnumDeclaration n, Void arg) {
        declarationFormatter.formatEnum(n, arg);
    }

    @Override
    public void visit(com.github.javaparser.ast.expr.ArrayInitializerExpr n, Void arg) {
        arrayInitializerFormatter.format(n, arg);
    }

    // JavaParser splits int[] a, b; into per-declarator printing; re-emit extra [] and type-use
    // annotations for additional declarators. R4/R3: '=' + initializer may break; R10: type-use
    // annotations on array dimensions stay next to '[]'. R1: huge literal + chains get forced line
    // break so chunking sees stable column (same as visit(StringLiteralExpr)).
    @Override
    public void visit(VariableDeclarator n, Void arg) {
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        n.getName().accept(this, arg);
        printExtraArrayDimensionsAfterDeclaratorName(n, arg);
        if (n.getInitializer().isPresent()) {
            Expression init = n.getInitializer().get();
            printer.print(" =");
            if (initializerBreaksAfterEquals(init)) {
                printer.println();
                ctx.printCont();
            } else {
                printer.print(" ");
            }
            ctx.accept(init, arg);
        }
        printCapturedStatementEndingComments(n);
    }

    private void printExtraArrayDimensionsAfterDeclaratorName(VariableDeclarator n, Void arg) {
        n.findAncestor(NodeWithVariables.class)
                .ifPresent(
                        ancestor ->
                                ((NodeWithVariables<?>) ancestor)
                                        .getMaximumCommonType()
                                        .ifPresent(
                                                commonType -> {
                                                    final Type type = n.getType();
                                                    @Nullable ArrayType arrayType = null;
                                                    for (int i = commonType.getArrayLevel();
                                                            i < type.getArrayLevel();
                                                            i++) {
                                                        if (arrayType == null) {
                                                            arrayType = (ArrayType) type;
                                                        } else {
                                                            arrayType =
                                                                    (ArrayType) arrayType.getComponentType();
                                                        }
                                                        printAnnotations(arrayType.getAnnotations(), true, arg);
                                                        printer.print("[]");
                                                    }
                                                }));
    }

    private boolean initializerBreaksAfterEquals(Expression init) {
        if (CommentUtils.hasLeadingLineOrBlockComment(init) || CommentUtils.initializerPrefixBreaksLine(init)) {
            return true;
        }
        boolean inlineWouldOverflow =
                ctx.column() + 1 + WidthMeasurer.flatWidth(init, fmt) > fmt.lineLength();
        int continuationRhsBudget =
                Math.max(1, fmt.lineLength() - (fmt.continuationIndentSize() + fmt.indentSize()));
        boolean rhsFitsSingleContinuationLine =
                WidthMeasurer.flatWidth(init, fmt) <= continuationRhsBudget;
        int tailWidth = stringLiteralFormatter.tailWidthAfterEqualsForInitializerBreakHeuristic(init);
        boolean longStringLikeInitializer =
                stringLiteralFormatter.initializerNeedsForcedBreakBeforeChunking(init);
        if ((inlineWouldOverflow && rhsFitsSingleContinuationLine)
                || (tailWidth >= 0 && ctx.column() + tailWidth > fmt.lineLength())) {
            return true;
        }
        return longStringLikeInitializer;
    }

    // R2: block lambda uses K&R '{'. R1: empty block with comments must print braces+comments so
    // re-parse does not re-attach comment nodes outside the block. R9: optional blank line between
    // statements in block body mirrors method body rules.
    @Override
    public void visit(LambdaExpr n, Void arg) {
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        printLambdaParameters(n, arg);
        printer.print(" -> ");
        if (n.getBody() instanceof BlockStmt block) {
            if (block.getStatements() == null || block.getStatements().isEmpty()) {
                // R1: Empty statement list but comments inside the block must stay between { and }, not
                // after "{}", or the second parse re-attaches them and idempotency breaks.
                if (block.getComment().isPresent() || !block.getOrphanComments().isEmpty()) {
                    printOrphanCommentsBeforeThisChildNode(block);
                    printComment(block.getComment(), arg);
                    printer.print("{");
                    printer.println();
                    printer.indent();
                    printOrphanCommentsEnding(block);
                    printer.unindent();
                    printer.print("}");
                } else {
                    printer.print("{}");
                    printOrphanCommentsEnding(block);
                }
                printOrphanCommentsEnding(n);
                return;
            }
            printer.print("{");
            printer.println();
            printer.indent();
            List<Comment> blockContainedComments = null;
            @Nullable Statement prev = null;
            for (Statement s : block.getStatements()) {
                // Mirror {@link #visit(BlockStmt)} blank-line rules (R9/R10): ignore gaps explained by comments.
                if (prev != null && prev.getRange().isPresent() && s.getRange().isPresent()) {
                    int prevEnd = prev.getRange().get().end.line;
                    int curStart = s.getRange().get().begin.line;
                    if (curStart > prevEnd + 1) {
                        if (blockContainedComments == null) {
                            blockContainedComments = block.getAllContainedComments();
                        }
                        boolean hasInterveningComment =
                                CommentUtils.hasCommentBetweenStatements(blockContainedComments, prev, s);
                        boolean currentStatementPrintsCommentBeforeCode =
                                CommentUtils.hasLineOrBlockCommentPrintedBeforeNode(s);
                        if (!hasInterveningComment
                                && !currentStatementPrintsCommentBeforeCode) {
                            printer.println();
                        }
                    }
                }
                s.accept(this, arg);
                printer.println();
                prev = s;
            }
            printOrphanCommentsEnding(block);
            printer.unindent();
            printer.print("}");
        } else if (n.getBody() instanceof ExpressionStmt es) {
            // Expression lambdas are stored as ExpressionStmt; must not print a statement terminator.
            es.getExpression().accept(this, arg);
        } else {
            n.getBody().accept(this, arg);
        }
        printOrphanCommentsEnding(n);
    }

    // R8: when lambda params wrap, the closing ')' always goes on its own line so that the trailing
    // ' ->' arrow reads as a continuation marker rather than disappearing into the tail of a long
    // parameter line. The line aligns to the opener '(' column so the closer matches the standard
    // Rule 8 placement (closing delimiter on its own line at the opener's indentation column). This
    // is independent of closingParenOnNewLine, which controls non-lambda call/declaration parens.
    private void printLambdaParameters(LambdaExpr n, Void arg) {
        int openParenStartColumn = 0;
        if (n.isEnclosingParameters()) {
            openParenStartColumn = ctx.column();
            printer.print("(");
        }
        NodeList<Parameter> ps = n.getParameters();
        // Unparenthesized lambda params (single param without parens) cannot wrap — there's no
        // comma list and no enclosing delimiters to anchor a continuation. Single parenthesized
        // params likewise have nothing to break on. Only multi-param parenthesized lists wrap.
        if (!isNullOrEmpty(ps)) {
            boolean canWrapParams = n.isEnclosingParameters() && ps.size() > 1;
            if (canWrapParams && argumentListFormatter.paramsNeedWrap(ps)) {
                argumentListFormatter.printParametersListForLambda(ps, arg, openParenStartColumn);
                printer.println();
                ctx.padToColumn(openParenStartColumn);
            } else {
                for (int i = 0; i < ps.size(); i++) {
                    ps.get(i).accept(this, arg);
                    if (i < ps.size() - 1) {
                        printer.print(", ");
                    }
                }
            }
        }
        if (n.isEnclosingParameters()) {
            printer.print(")");
        }
    }

    // R4: print normalised AST text-block content without reflowing its interior.
    @Override
    public void visit(TextBlockLiteralExpr n, Void arg) {
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        printer.print("\"\"\"");
        printer.print(printerEndOfLine);
        printer.print(n.getValue());
        printer.print("\"\"\"");
        printOrphanCommentsEnding(n);
    }

    @Override
    public void visit(StringLiteralExpr n, Void arg) {
        stringLiteralFormatter.formatStringLiteral(n, arg);
    }

    // Switch expressions: route entries through the shared printSwitchEntry helper.
    @Override
    public void visit(SwitchExpr n, Void arg) {
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        printer.print("switch (");
        n.getSelector().accept(this, arg);
        printer.println(") {");
        printer.indent();
        for (SwitchEntry entry : n.getEntries()) {
            printSwitchEntry(entry, arg);
        }
        printer.unindent();
        printer.print("}");
        printOrphanCommentsEnding(n);
    }

    @Override
    public void visit(SwitchStmt n, Void arg) {
        printOrphanCommentsBeforeThisChildNode(n);
        printComment(n.getComment(), arg);
        printer.print("switch (");
        n.getSelector().accept(this, arg);
        printer.println(") {");
        if (n.getEntries() != null) {
            printer.indent();
            for (SwitchEntry e : n.getEntries()) {
                e.accept(this, arg);
            }
            printer.unindent();
        }
        printer.print("}");
        printOrphanCommentsEnding(n);
    }

    // Both switch statements (colon-style by tradition, arrow-style since 14) and switch
    // expressions (typically arrow-style; colon-style with `yield` is JLS-legal) route through
    // the same printSwitchEntry helper so STATEMENT_GROUP statements are emitted and
    // `case A, default ->` tail labels are rendered uniformly.
    @Override
    public void visit(SwitchEntry n, Void arg) {
        printSwitchEntry(n, arg);
    }

    // R4: ' when ' on same line if it fits; else R3 continuation with 'when' at margin.
    private void printSwitchWhenGuard(Expression guard, Void arg) {
        int flat = ctx.column() + SWITCH_GUARD_KEYWORD_WIDTH + WidthMeasurer.flatWidth(guard, fmt);
        if (flat <= fmt.lineLength()) {
            printer.print(" when ");
            guard.accept(this, arg);
        } else {
            printer.println();
            ctx.printCont();
            printer.print("when ");
            guard.accept(this, arg);
        }
    }

    /**
     * Prints one {@link SwitchEntry} including a trailing newline, regardless of body shape.
     * STATEMENT_GROUP (colon-style) bodies are always multi-line; arrow-style bodies inline a
     * single statement when there is no leading comment, otherwise multi-line. Callers must NOT
     * print extra newlines around the call.
     */
    private void printSwitchEntry(SwitchEntry entry, Void arg) {
        printOrphanCommentsBeforeThisChildNode(entry);
        printComment(entry.getComment(), arg);
        boolean colonStyle = entry.getType() == SwitchEntry.Type.STATEMENT_GROUP;
        NodeList<Expression> labels = entry.getLabels();
        if (isNullOrEmpty(labels)) {
            printer.print("default");
        } else {
            printer.print("case ");
            argumentListFormatter.printCommaSeparatedExprs(labels, arg);
            if (entry.isDefault()) {
                printer.print(", default");
            }
        }
        entry.getGuard().ifPresent(guard -> printSwitchWhenGuard(guard, arg));
        printer.print(colonStyle ? ":" : " ->");
        NodeList<Statement> stmts = entry.getStatements();
        if (stmts == null || stmts.isEmpty()) {
            printer.println();
            printer.indent();
            printOrphanCommentsEnding(entry);
            printer.unindent();
            return;
        }
        boolean inlineArrow = !colonStyle
                && stmts.size() == SINGLE_ITEM_COUNT
                && !CommentUtils.hasLeadingLineOrBlockComment(stmts.get(0));
        if (inlineArrow) {
            printer.print(" ");
            stmts.get(0).accept(this, arg);
            printer.println();
            printer.indent();
            printOrphanCommentsEnding(entry);
            printer.unindent();
            return;
        }
        printer.println();
        printer.indent();
        for (Statement s : stmts) {
            s.accept(this, arg);
            printer.println();
        }
        printOrphanCommentsEnding(entry);
        printer.unindent();
    }

}
