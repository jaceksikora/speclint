package com.speclint.review;

/** How serious a failed rule is, and how many points it costs. */
enum Severity {

	HIGH(15), MEDIUM(10), LOW(5);

	private final int points;

	Severity(int points) {
		this.points = points;
	}

	int points() {
		return this.points;
	}

}
