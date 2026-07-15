package com.machinecoding.repository;

import com.machinecoding.model.workflow.WorkflowRun;
import org.springframework.stereotype.Repository;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class WorkflowRunRepository {

	private final Map<String, WorkflowRun> store = new ConcurrentHashMap<>();

	public WorkflowRun save(WorkflowRun run) {
		store.put(run.getId(), run);
		return run;
	}

	public Optional<WorkflowRun> findById(String id) {
		return Optional.ofNullable(store.get(id));
	}
}
