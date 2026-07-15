package com.machinecoding.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BranchRule {

	/**
	 * Spell expression evaluated against run collected data, e.g. {@code yearsOfExp > 2}.
	 * If a referenced field is missing, the rule does not match.
	 */
	private String expression;
	private String nextTaskId;
}
