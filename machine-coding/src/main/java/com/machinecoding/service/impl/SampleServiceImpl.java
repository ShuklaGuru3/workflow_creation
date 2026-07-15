package com.machinecoding.service.impl;

import com.machinecoding.service.SampleService;
import org.springframework.stereotype.Service;

@Service
public class SampleServiceImpl implements SampleService {

	@Override
	public String getStatus() {
		return "Application is ready for machine coding";
	}
}
