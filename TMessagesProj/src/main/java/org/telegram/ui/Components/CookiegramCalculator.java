package org.telegram.ui.Components;

import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;

import org.telegram.utils.settings.SharedSettings;

import java.math.BigDecimal;
import java.math.MathContext;

/**
 * Type an expression and "=" in the message field and the result is appended: "128*8=" becomes "128*8=1024".
 * Supports + - * / x ^ %, brackets and decimals. Only reacts when the "=" is typed, so the result can be deleted.
 */
public class CookiegramCalculator implements TextWatcher {

    private final EditText editText;
    private boolean busy;
    private boolean typedEquals;

    public CookiegramCalculator(EditText editText) {
        this.editText = editText;
    }

    @Override
    public void beforeTextChanged(CharSequence s, int start, int count, int after) {
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
        typedEquals = !busy && before == 0 && count == 1 && start == s.length() - 1 && s.charAt(start) == '=';
    }

    @Override
    public void afterTextChanged(Editable s) {
        if (busy || !typedEquals || !SharedSettings.calcInInput.get()) {
            return;
        }
        typedEquals = false;
        final int length = s.length();
        if (length < 3 || editText.getSelectionStart() != length) {
            return;
        }
        int start = length - 1;
        while (start > 0 && isExpressionChar(s.charAt(start - 1))) {
            start--;
        }
        final String result = evaluate(s.subSequence(start, length - 1).toString());
        if (result == null) {
            return;
        }
        busy = true;
        try {
            s.append(result);
        } finally {
            busy = false;
        }
    }

    private static boolean isExpressionChar(char c) {
        return (c >= '0' && c <= '9') || c == ' ' || c == '+' || c == '-' || c == '*' || c == '/' || c == '\u00d7' || c == '\u00f7'
                || c == '^' || c == '%' || c == '(' || c == ')' || c == '.' || c == ',';
    }

    /** @return the formatted result or null if the text is not a valid expression */
    public static String evaluate(String expression) {
        String e = expression.replace('\u00d7', '*').replace('\u00f7', '/').replace(',', '.').replace(" ", "");
        boolean hasDigit = false;
        boolean hasOperator = false;
        for (int i = 0; i < e.length(); i++) {
            final char c = e.charAt(i);
            if (c >= '0' && c <= '9') {
                hasDigit = true;
            } else if (i > 0 && (c == '+' || c == '-' || c == '*' || c == '/' || c == '^' || c == '%')) {
                hasOperator = true;
            }
        }
        if (!hasDigit || !hasOperator) {
            return null;
        }
        try {
            Parser parser = new Parser(e);
            double value = parser.parseExpression();
            if (!parser.atEnd() || Double.isNaN(value) || Double.isInfinite(value)) {
                return null;
            }
            return format(value);
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static String format(double value) {
        if (Math.abs(value) >= 1e15) {
            return String.valueOf(value);
        }
        BigDecimal decimal = new BigDecimal(value).round(new MathContext(12)).stripTrailingZeros();
        return decimal.toPlainString();
    }

    private static class Parser {
        private final String text;
        private int pos;

        Parser(String text) {
            this.text = text;
        }

        boolean atEnd() {
            return pos >= text.length();
        }

        private char peek() {
            return pos < text.length() ? text.charAt(pos) : '\0';
        }

        double parseExpression() {
            double value = parseTerm();
            while (peek() == '+' || peek() == '-') {
                final char op = text.charAt(pos++);
                final double right = parseTerm();
                value = op == '+' ? value + right : value - right;
            }
            return value;
        }

        private double parseTerm() {
            double value = parsePower();
            while (peek() == '*' || peek() == '/') {
                final char op = text.charAt(pos++);
                final double right = parsePower();
                if (op == '/' && right == 0) {
                    throw new ArithmeticException("division by zero");
                }
                value = op == '*' ? value * right : value / right;
            }
            return value;
        }

        private double parsePower() {
            final double base = parseUnary();
            if (peek() == '^') {
                pos++;
                return Math.pow(base, parsePower());
            }
            return base;
        }

        private double parseUnary() {
            if (peek() == '-') {
                pos++;
                return -parseUnary();
            }
            if (peek() == '+') {
                pos++;
                return parseUnary();
            }
            double value = parsePrimary();
            while (peek() == '%') {
                pos++;
                value = value / 100.0;
            }
            return value;
        }

        private double parsePrimary() {
            if (peek() == '(') {
                pos++;
                final double value = parseExpression();
                if (peek() != ')') {
                    throw new IllegalArgumentException("missing )");
                }
                pos++;
                return value;
            }
            final int start = pos;
            while ((peek() >= '0' && peek() <= '9') || peek() == '.') {
                pos++;
            }
            if (start == pos) {
                throw new IllegalArgumentException("number expected");
            }
            return Double.parseDouble(text.substring(start, pos));
        }
    }
}
