package com.baimo.cosmiStat.util;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import me.clip.placeholderapi.PlaceholderAPI;

/**
 * ======================================================================
 *  PlaceholderConditionEvaluator（无日志 / 无自定义占位符 轻量版）
 * ----------------------------------------------------------------------
 *  - 功能：解析并求值包含括号、逻辑运算符 (&&, ||) 及比较运算符的表达式。
 *  - 支持占位符：仅 PlaceholderAPI %xxx%。
 *  - 支持数学函数：min/max/floor/ceil/round/abs/pow/sqrt……
 *  - 线程模型：同步 parse(...) ；异步 parseAndEvaluateAsync(...) 使用 Bukkit 任务。
 * ======================================================================
 */
public class PlaceholderConditionEvaluator {

    /* ------------------------------------------------------------------ */
    /* 静态字段 —— 插件实例、数学函数                                       */
    /* ------------------------------------------------------------------ */
    private static JavaPlugin plugin;   // 用于调度 Bukkit 任务



    /* ================================================================== */
    /* 1. 公共初始化与基本工具                                            */
    /* ================================================================== */

    /** 初始化：在插件 onEnable() 中调用一次即可 */
    public static void init(JavaPlugin pluginInstance) {
        plugin = pluginInstance;
    }

    /** 判断字符串是否为布尔值 */
    private static boolean isBooleanResult(String str) {
        if (str == null) return false;
        String t = str.trim().toLowerCase();
        return "true".equals(t) || "false".equals(t);
    }

    /* ================================================================== */
    /* 2. 数学表达式计算                                                  */
    /* ================================================================== */

    /** 计算数学表达式（使用统一的 FormulaCalculatorUtil） */
    public static double calculateMathExpression(String expression) {
        if (expression == null || expression.trim().isEmpty()) return 0.0;

        try {
            // 使用统一的 FormulaCalculatorUtil 进行计算
            return FormulaCalculatorUtil.calculate(expression);
        } catch (Exception e) {
            return 0.0; // 解析失败返回 0
        }
    }

    /** 判断字符串中是否包含数学符号或函数 */
    public static boolean containsMathExpression(String expression) {
        if (expression == null || expression.isEmpty()) return false;
        // 使用 FormulaCalculatorUtil 的方法判断是否包含数学表达式
        return FormulaCalculatorUtil.containsMathExpression(expression);
    }

    /* ================================================================== */
    /* 3. 布尔表达式校验（同步 / 异步）                                   */
    /* ================================================================== */

    /** 同步：多行 AND 校验 */
    public static boolean checkAllLines(Player player, List<String> lines) {
        if (lines == null || lines.isEmpty()) return true;
        for (String line : lines)
            try { if (!parse(player, line)) return false; }
            catch (ParseException e) { return false; }
        return true;
    }

    /** 同步：单行解析 */
    public static boolean parse(Player player, String expression) throws ParseException {
        Tokenizer tokenizer = new Tokenizer(expression);
        Parser parser   = new Parser(tokenizer);
        Node   ast      = parser.parseExpression();
        if (tokenizer.getCurrentToken().getType() != TokenType.EOF)
            throw new ParseException("多余内容: " + tokenizer.getCurrentToken().getValue());
        return ast.evaluate(player);
    }

    /** 异步：单行解析（高并发友好） */
    public CompletableFuture<Boolean> parseAndEvaluateAsync(String expression, Player player) {
        CompletableFuture<Boolean> future = new CompletableFuture<>();
        if (plugin == null) { future.complete(false); return future; }

        // 计算密集型逻辑放异步
        runAsync(() -> {
            try {
                final boolean result = parse(player, expression);
                // 在主线程完成 future，保持线程安全
                runOnMainThread(() -> future.complete(result));
            } catch (Exception e) {
                // 在主线程完成 future，保持线程安全
                runOnMainThread(() -> future.complete(false));
            }
        });
        return future;
    }

    /** 异步：多行 AND 校验 */
    public CompletableFuture<Boolean> checkAllLinesAsync(Player player, List<String> lines) {
        if (lines == null || lines.isEmpty()) return CompletableFuture.completedFuture(true);
        // 递归串行检查
        return checkLinesRecursivelyAsync(player, lines, 0);
    }

    private CompletableFuture<Boolean> checkLinesRecursivelyAsync(Player player, List<String> lines, int index) {
        if (index >= lines.size()) return CompletableFuture.completedFuture(true);
        return parseAndEvaluateAsync(lines.get(index), player).thenCompose(pass -> {
            if (!pass) return CompletableFuture.completedFuture(false);
            return checkLinesRecursivelyAsync(player, lines, index + 1);
        });
    }

    /* ★—————————————————— 线程工具 ——————————————————★ */
    private void runOnMainThread(Runnable task) {
        new BukkitRunnable() { @Override public void run() { task.run(); } }.runTask(plugin);
    }
    private void runAsync(Runnable task) {
        new BukkitRunnable() { @Override public void run() { task.run(); } }.runTaskAsynchronously(plugin);
    }

    /* ================================================================== */
    /* 4. 词法 / 语法 / AST 实现                                           */
    /* ================================================================== */

    /* ---------- Token 定义 ---------- */
    private enum TokenType { LPAREN, RPAREN, AND, OR, OPERATOR, LITERAL, EOF }
    private static class Token {
        final TokenType type; final String value;
        Token(TokenType t, String v) { type = t; value = v; }
        TokenType getType()  { return type; }
        String    getValue() { return value; }
    }

    /* ---------- 解析异常 ---------- */
    public static class ParseException extends Exception {
        public ParseException(String msg) { super(msg); }
    }

    /* ---------- AST 节点接口 ---------- */
    private interface Node { boolean evaluate(Player player); }

    /* ---------- AST 节点实现 ---------- */
    private static class OrNode implements Node {
        private final Node l, r; OrNode(Node l, Node r) { this.l=l; this.r=r; }
        public boolean evaluate(Player p) { return l.evaluate(p) || r.evaluate(p); }
    }
    private static class AndNode implements Node {
        private final Node l, r; AndNode(Node l, Node r) { this.l=l; this.r=r; }
        public boolean evaluate(Player p) { return l.evaluate(p) && r.evaluate(p); }
    }

    /** 比较类型 */
    private enum Cmp { GT(">"), GE(">="), LT("<"), LE("<="), EQ("=="), NE("!="),
                       STR_CONTAINS(">>"), STR_NOT_CONTAINS("!>>"),
                       STR_CONTAINED("<<"), STR_NOT_CONTAINED("!<<");
        final String sym; Cmp(String s){sym=s;} public String toString(){return sym;}
        static Cmp of(String s){ for(Cmp c:values()) if(c.sym.equals(s)) return c;
            throw new IllegalArgumentException("未知运算符: "+s);}
    }

    /** 比较节点：计算占位符后再比较 */
    private static class ComparisonNode implements Node {
        private final String leftRaw, rightRaw; private final Cmp cmp;
        ComparisonNode(String l, String op, String r){ leftRaw=l; rightRaw=r; cmp=Cmp.of(op); }

        public boolean evaluate(Player player) {
            String left  = PlaceholderAPI.setPlaceholders(player, leftRaw);
            String right = PlaceholderAPI.setPlaceholders(player, rightRaw);

            // 先尝试数学比较
            Double a = parseNumber(left), b = parseNumber(right);
            if (a != null && b != null) return numericCompare(a, b, cmp);

            // 再尝试布尔比较
            if (isBooleanResult(left) || isBooleanResult(right))
                return booleanCompare(Boolean.parseBoolean(left), Boolean.parseBoolean(right), cmp);

            // 最后字符串比较/包含
            return stringCompare(left, right, cmp);
        }

        /* ---------- 辅助比较 ---------- */
        private static Double parseNumber(String s) {
            try { return Double.parseDouble(s.trim()); } catch (NumberFormatException e){ return null; }
        }
        private static boolean numericCompare(double a,double b,Cmp c){
            switch(c){case GT:return a>b; case GE:return a>=b; case LT:return a<b;
                       case LE:return a<=b; case EQ:return a==b; case NE:return a!=b;
                       default:return false;}
        }
        private static boolean booleanCompare(boolean a,boolean b,Cmp c){
            return c==Cmp.EQ ? a==b : c==Cmp.NE && a!=b;
        }
        private static boolean stringCompare(String l,String r,Cmp c){
            switch(c){
                case EQ:  return l.equals(r);
                case NE:  return !l.equals(r);
                case GT:  return l.compareTo(r) >0;
                case GE:  return l.compareTo(r)>=0;
                case LT:  return l.compareTo(r) <0;
                case LE:  return l.compareTo(r)<=0;
                case STR_CONTAINS:       return l.contains(r);
                case STR_NOT_CONTAINS:   return !l.contains(r);
                case STR_CONTAINED:      return r.contains(l);
                case STR_NOT_CONTAINED:  return !r.contains(l);
                default:                 return false;
            }
        }
    }

    /* ---------- 语法分析器 ---------- */
    private static class Parser {
        private final Tokenizer tk;
        Parser(Tokenizer t){ tk=t; }
        Node parseExpression() throws ParseException { return parseOr(); }

        private Node parseOr() throws ParseException {
            Node n = parseAnd();
            while(tk.getCurrentToken().getType()==TokenType.OR){ tk.nextToken(); n=new OrNode(n,parseAnd()); }
            return n;
        }
        private Node parseAnd() throws ParseException {
            Node n = parsePrimary();
            while(tk.getCurrentToken().getType()==TokenType.AND){ tk.nextToken(); n=new AndNode(n,parsePrimary()); }
            return n;
        }
        private Node parsePrimary() throws ParseException {
            if(tk.getCurrentToken().getType()==TokenType.LPAREN){
                tk.nextToken(); Node n=parseExpression();
                if(tk.getCurrentToken().getType()!=TokenType.RPAREN) throw new ParseException("缺少右括号 )");
                tk.nextToken(); return n;
            }
            return parseComparison();
        }
        private Node parseComparison() throws ParseException {
            String left = expect(TokenType.LITERAL,"缺少左操作数");
            String op   = expect(TokenType.OPERATOR,"缺少比较运算符");
            String right= expect(TokenType.LITERAL,"缺少右操作数");
            return new ComparisonNode(left,op,right);
        }
        private String expect(TokenType t,String msg) throws ParseException{
            Token cur=tk.getCurrentToken();
            if(cur.getType()!=t) throw new ParseException(msg+": "+cur.getValue());
            tk.nextToken(); return cur.getValue();
        }
    }

    /* ---------- 词法分析器 ---------- */
    private static class Tokenizer {
        private final String input; private int pos=0; private Token cur;
        private static final String[] OPS={"!>>","!<<",">=","<=","==","!=",
                                           ">>","<<",">","<","="};
        Tokenizer(String in) throws ParseException { if(in==null)throw new ParseException("表达式为空");
            input=in; nextToken();}
        Token getCurrentToken(){ return cur; }

        void nextToken() throws ParseException {
            skipWs(); if(pos>=input.length()){cur=new Token(TokenType.EOF,""); return;}
            char ch=input.charAt(pos);

            /* 括号 */
            if(ch=='('){pos++;cur=new Token(TokenType.LPAREN,"(");return;}
            if(ch==')'){pos++;cur=new Token(TokenType.RPAREN,")");return;}

            /* 逻辑运算符 */
            if(match("&&")){cur=new Token(TokenType.AND,"&&");pos+=2;return;}
            if(match("||")){cur=new Token(TokenType.OR,"||");pos+=2;return;}

            /* 比较运算符 */
            for(String op:OPS) if(match(op)){cur=new Token(TokenType.OPERATOR,op);pos+=op.length();return;}

            /* 字面量 */
            cur=new Token(TokenType.LITERAL,readLiteral());
        }

        /* ---------- 私有工具 ---------- */
        private boolean match(String s){
            return input.regionMatches(pos,s,0,s.length());
        }
        private void skipWs(){ while(pos<input.length()&&Character.isWhitespace(input.charAt(pos))) pos++; }
        private boolean startsWithOp(){
            for(String op:OPS) if(match(op)) return true; return false;
        }
        private String readLiteral(){
            int start=pos; boolean inQuote=false; char quote=0;
            while(pos<input.length()){
                char c=input.charAt(pos);
                if(inQuote){
                    if(c=='\\'){pos+=2; continue;}
                    if(c==quote){pos++; break;}
                    pos++; continue;
                }
                if(c=='"'||c=='\''){inQuote=true; quote=c; pos++; continue;}
                if(Character.isWhitespace(c)||c=='('||c==')'||match("&&")||match("||")||startsWithOp()) break;
                pos++;
            }
            return input.substring(start,pos);
        }
    }
}
