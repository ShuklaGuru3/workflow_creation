package com.machinecoding.service.engine;

import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Evaluates simple spell expressions against collected run data.
 * Supported forms: {@code fieldName > 2}, {@code interviewPassed == true}, {@code role == "Backend"}.
 * Operators: {@code >}, {@code <}, {@code >=}, {@code <=}, {@code ==}, {@code !=}.
 * If the left-hand field is missing from data, evaluation returns empty (rule does not match).
 */
public final class ExpressionEvaluator {

	private static final Pattern EXPRESSION = Pattern.compile(
			"^\\s*([a-zA-Z_][a-zA-Z0-9_]*)\\s*(>=|<=|!=|==|>|<)\\s*(.+)\\s*$");

	private ExpressionEvaluator() {
	}

	public static Optional<Boolean> evaluate(String expression, Map<String, Object> data) {
		if (expression == null || expression.isBlank()) {
			return Optional.empty();
		}

		Matcher matcher = EXPRESSION.matcher(expression.trim());
		if (!matcher.matches()) {
			throw new IllegalArgumentException("Unsupported expression: " + expression);
		}

		String field = matcher.group(1);
		String op = matcher.group(2);
		String rawRight = matcher.group(3).trim();

		if (!data.containsKey(field) || data.get(field) == null) {
			return Optional.empty();
		}

		Object left = data.get(field);
		Object right = parseLiteral(rawRight);
		return Optional.of(compare(left, op, right));
	}

	private static Object parseLiteral(String raw) {
		if ("true".equalsIgnoreCase(raw) || "false".equalsIgnoreCase(raw)) {
			return Boolean.parseBoolean(raw);
		}
		if ((raw.startsWith("\"") && raw.endsWith("\"")) || (raw.startsWith("'") && raw.endsWith("'"))) {
			return raw.substring(1, raw.length() - 1);
		}
		try {
			if (raw.contains(".")) {
				return Double.parseDouble(raw);
			}
			return Long.parseLong(raw);
		} catch (NumberFormatException ignored) {
			return raw;
		}
	}

	private static boolean compare(Object left, String op, Object right) {
		if (left instanceof Boolean || right instanceof Boolean) {
			boolean l = toBoolean(left);
			boolean r = toBoolean(right);
			return switch (op) {
				case "==" -> l == r;
				case "!=" -> l != r;
				default -> throw new IllegalArgumentException("Operator " + op + " not valid for boolean");
			};
		}

		if (left instanceof Number || right instanceof Number) {
			double l = toDouble(left);
			double r = toDouble(right);
			return switch (op) {
				case ">" -> l > r;
				case "<" -> l < r;
				case ">=" -> l >= r;
				case "<=" -> l <= r;
				case "==" -> Double.compare(l, r) == 0;
				case "!=" -> Double.compare(l, r) != 0;
				default -> false;
			};
		}

		String l = String.valueOf(left);
		String r = String.valueOf(right);
		return switch (op) {
			case "==" -> l.equals(r);
			case "!=" -> !l.equals(r);
			default -> throw new IllegalArgumentException("Operator " + op + " not valid for text");
		};
	}

	private static boolean toBoolean(Object value) {
		if (value instanceof Boolean b) {
			return b;
		}
		return Boolean.parseBoolean(String.valueOf(value));
	}

	private static double toDouble(Object value) {
		if (value instanceof Number n) {
			return n.doubleValue();
		}
		return Double.parseDouble(String.valueOf(value));
	}
}
