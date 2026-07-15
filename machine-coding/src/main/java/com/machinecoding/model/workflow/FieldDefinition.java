package com.machinecoding.model.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FieldDefinition {

	private String key;
	private String label;
	private FieldType type;
	private boolean required;
	/** Used when type is SINGLE_SELECT or MULTI_SELECT. */
	private List<String> options;
}
