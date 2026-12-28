package com.speclint;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// No local passwords: do not create the default in-memory user.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class SpeclintApplication {

	public static void main(String[] args) {
		SpringApplication.run(SpeclintApplication.class, args);
	}

}
