
import java.io.*;
import java.util.*;

public class SemanticAnalyzer {

    static class Token {
        String type, lexeme;
        int line;

        Token(String type, String lexeme, int line) {
            this.type = type;
            this.lexeme = lexeme;
            this.line = line;
        }
    }

    static ArrayList<Token> tokens = new ArrayList<>();
    static HashMap<String, String> symbolTable = new HashMap<>();
    static ArrayList<String> errors = new ArrayList<>();

    static final String ERROR = "ERROR";

    public static void main(String[] args) {

        try {
            readTokens();
            readSymbolTable();

            checkDuplicateDeclarations();
            checkUndeclaredIdentifiers();
            checkAssignments();
            checkConditions();

            saveErrors();

            System.out.println("Semantic Analysis Completed!");

            if (errors.isEmpty()) {
                System.out.println("No Semantic Errors Found.");
            } else {
                System.out.println("Semantic Errors Found: " + errors.size());
                for (String error : errors) {
                    System.out.println(error);
                }
            }

        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    // Read tokens from output.txt
    static void readTokens() throws IOException {

        BufferedReader br = new BufferedReader(
            new FileReader("output.txt")
        );

        String line;

        while ((line = br.readLine()) != null) {

            String[] parts = line.trim().split("\\s+");

            if (parts.length >= 3 &&
                parts[2].matches("\\d+")) {

                tokens.add(new Token(
                    parts[0],
                    parts[1],
                    Integer.parseInt(parts[2])
                ));
            }
        }

        br.close();
    }

    // Read variable types from symbol_table.txt
    static void readSymbolTable() throws IOException {

        BufferedReader br = new BufferedReader(
            new FileReader("symbol_table.txt")
        );

        String line;

        while ((line = br.readLine()) != null) {

            String[] parts = line.trim().split("\\s+");

            if (parts.length >= 3) {

                String name = parts[0];
                String type = parts[1];

                if (type.equals("int") ||
                    type.equals("char")) {

                    symbolTable.put(name, type);
                }
            }
        }

        br.close();
    }

    // Check multiple declarations
    static void checkDuplicateDeclarations() {

        HashSet<String> declared = new HashSet<>();

        for (int i = 0; i < tokens.size(); i++) {

            String type = tokens.get(i).lexeme;

            if (tokens.get(i).type.equals("KEYWORD") &&
                (type.equals("int") || type.equals("char"))) {

                i++;

                while (i < tokens.size()) {

                    Token t = tokens.get(i);

                    if (t.lexeme.equals(";")) {
                        break;
                    }

                    if (t.type.equals("ID")) {

                        if (!declared.add(t.lexeme)) {
                            addError(
                                "Multiple declaration of variable '" +
                                t.lexeme + "'", t.line
                            );
                        }
                    }

                    i++;
                }
            }
        }
    }

    // Check undeclared variables
    static void checkUndeclaredIdentifiers() {

        for (Token t : tokens) {

            if (t.type.equals("ID") &&
                !t.lexeme.equals("main") &&
                !symbolTable.containsKey(t.lexeme)) {

                addError(
                    "Undeclared identifier '" +
                    t.lexeme + "'", t.line
                );
            }
        }
    }

    // Check assignment expressions
    static void checkAssignments() {

        for (int i = 0; i < tokens.size() - 1; i++) {

            if (tokens.get(i).type.equals("ID") &&
                tokens.get(i + 1).lexeme.equals("=")) {

                String variable = tokens.get(i).lexeme;
                String leftType = symbolTable.get(variable);

                if (leftType == null) {
                    continue;
                }

                int start = i + 2;
                int end = start;
                int brackets = 0;

                while (end < tokens.size()) {

                    String x = tokens.get(end).lexeme;

                    if (x.equals("(")) brackets++;
                    if (x.equals(")")) {
                        if (brackets == 0) break;
                        brackets--;
                    }

                    if (brackets == 0 &&
                        (x.equals(";") || x.equals(","))) {
                        break;
                    }

                    end++;
                }

                ArrayList<String> expression =
                    new ArrayList<>();

                for (int j = start; j < end; j++) {
                    expression.add(tokens.get(j).lexeme);
                }

                String rightType = evaluate(expression);

                if (!rightType.equals(ERROR) &&
                    !leftType.equals(rightType)) {

                    addError(
                        "Type mismatch: cannot assign " +
                        rightType + " to " + leftType +
                        " variable '" + variable + "'",
                        tokens.get(i).line
                    );
                }
            }
        }
    }

    // Check if, while and for conditions
    static void checkConditions() {

        for (int i = 0; i < tokens.size(); i++) {

            String keyword = tokens.get(i).lexeme;

            if (keyword.equals("if") ||
                keyword.equals("while") ||
                keyword.equals("for")) {

                int start = i + 2;

                if (start >= tokens.size()) continue;

                int end = start;
                int brackets = 1;

                while (end < tokens.size() && brackets > 0) {

                    if (tokens.get(end).lexeme.equals("("))
                        brackets++;

                    if (tokens.get(end).lexeme.equals(")"))
                        brackets--;

                    end++;
                }

                ArrayList<String> parts = new ArrayList<>();

                for (int j = start; j < end - 1; j++) {
                    parts.add(tokens.get(j).lexeme);
                }

                if (keyword.equals("for")) {

                    ArrayList<ArrayList<String>> sections =
                        splitFor(parts);

                    for (ArrayList<String> section : sections) {

                        if (section.isEmpty()) continue;

                        String type = evaluateStatement(section);

                        if (!type.equals("int") &&
                            !type.equals(ERROR)) {

                            addError(
                                "Integer expected in for expression",
                                tokens.get(i).line
                            );
                        }
                    }

                } else {

                    String type = evaluate(parts);

                    if (!type.equals("int") &&
                        !type.equals(ERROR)) {

                        addError(
                            "Integer expected in conditional expression",
                            tokens.get(i).line
                        );
                    }
                }
            }
        }
    }

    // Separate for-loop expressions
    static ArrayList<ArrayList<String>> splitFor(
        ArrayList<String> parts) {

        ArrayList<ArrayList<String>> result =
            new ArrayList<>();

        ArrayList<String> current = new ArrayList<>();

        int brackets = 0;

        for (String s : parts) {

            if (s.equals("(")) brackets++;
            if (s.equals(")")) brackets--;

            if (s.equals(";") && brackets == 0) {
                result.add(current);
                current = new ArrayList<>();
            } else {
                current.add(s);
            }
        }

        result.add(current);

        return result;
    }

    // Evaluate assignment or expression
    static String evaluateStatement(ArrayList<String> expr) {

        if (expr.size() >= 3 && expr.get(1).equals("=")) {

            String variable = expr.get(0);
            String leftType = symbolTable.get(variable);

            ArrayList<String> right = new ArrayList<>(
                expr.subList(2, expr.size())
            );

            String rightType = evaluate(right);

            if (leftType != null &&
                !rightType.equals(ERROR) &&
                !leftType.equals(rightType)) {

                addError(
                    "Type mismatch in for-loop assignment",
                    0
                );

                return ERROR;
            }

            return leftType == null ? ERROR : leftType;
        }

        return evaluate(expr);
    }

    // Expression type checking
    static String evaluate(ArrayList<String> expr) {

        if (expr.isEmpty()) return ERROR;

        ExpressionParser parser = new ExpressionParser(expr);

        String type = parser.parseRelational();

        if (parser.position != expr.size()) {
            return ERROR;
        }

        return type;
    }

    static class ExpressionParser {

        ArrayList<String> expr;
        int position = 0;

        ExpressionParser(ArrayList<String> expr) {
            this.expr = expr;
        }

        String parseRelational() {

            String left = parseArithmetic();

            if (position < expr.size()) {

                String op = expr.get(position);

                if (Arrays.asList(
                    "<", ">", "<=", ">=", "==", "!="
                ).contains(op)) {

                    position++;

                    String right = parseArithmetic();

                    if (left.equals(ERROR) ||
                        right.equals(ERROR)) {
                        return ERROR;
                    }

                    if (!left.equals(right)) {
                        return ERROR;
                    }

                    return "int";
                }
            }

            return left;
        }

        String parseArithmetic() {

            String left = parseTerm();

            while (position < expr.size()) {

                String op = expr.get(position);

                if (!op.equals("+") && !op.equals("-")) {
                    break;
                }

                position++;

                String right = parseTerm();

                left = combine(left, right);
            }

            return left;
        }

        String parseTerm() {

            String left = parsePrimary();

            while (position < expr.size()) {

                String op = expr.get(position);

                if (!op.equals("*") && !op.equals("/")) {
                    break;
                }

                position++;

                String right = parsePrimary();

                left = combine(left, right);
            }

            return left;
        }

        String parsePrimary() {

            if (position >= expr.size()) return ERROR;

            String value = expr.get(position);
            position++;

            if (value.equals("(")) {

                String type = parseRelational();

                if (position < expr.size() &&
                    expr.get(position).equals(")")) {
                    position++;
                    return type;
                }

                return ERROR;
            }

            if (value.matches("\\d+")) {
                return "int";
            }

            if (value.matches("'.'")) {
                return "char";
            }

            if (symbolTable.containsKey(value)) {
                return symbolTable.get(value);
            }

            return ERROR;
        }
    }

    // Combine arithmetic types
    static String combine(String left, String right) {

        if (left.equals(ERROR) || right.equals(ERROR)) {
            return ERROR;
        }

        if (left.equals(right)) {
            return left;
        }

        return ERROR;
    }

    // Save semantic errors
    static void saveErrors() throws IOException {

        BufferedWriter bw = new BufferedWriter(
            new FileWriter("semantic_errors.txt")
        );

        if (errors.isEmpty()) {

            bw.write("No Semantic Errors Found.");

        } else {

            for (String error : errors) {
                bw.write(error);
                bw.newLine();
            }
        }

        bw.close();
    }

    static void addError(String message, int line) {

        String error = "Line " + line + ": " + message;

        if (!errors.contains(error)) {
            errors.add(error);
        }
    }
}
