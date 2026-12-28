package com.speclint;

import org.springframework.boot.SpringApplication;

public class TestSpeclintApplication {

	public static void main(String[] args) {
		SpringApplication.from(SpeclintApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
