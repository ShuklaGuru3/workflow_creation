package com.machinecoding.service.engine;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExpressionEvaluatorTest {

	@Test
	void evaluatesNumericComparison() {
		Optional<Boolean> result = ExpressionEvaluator.evaluate("yearsOfExp > 2", Map.of("yearsOfExp", 5));
		assertTrue(result.isPresent());
		assertEquals(true, result.get());
	}

	@Test
	void missingFieldDoesNotMatch() {
		Optional<Boolean> result = ExpressionEvaluator.evaluate("yearsOfExp > 2", Map.of());
		assertTrue(result.isEmpty());
	}

	@Test
	void evaluatesBooleanEquality() {
		Optional<Boolean> result = ExpressionEvaluator.evaluate(
				"interviewPassed == true", Map.of("interviewPassed", true));
		assertTrue(result.isPresent());
		assertEquals(true, result.get());
	}
}
