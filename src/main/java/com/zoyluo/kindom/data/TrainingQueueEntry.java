package com.zoyluo.kindom.data;

public class TrainingQueueEntry {
	public String soldierType;
	public int remainingTicks;

	public TrainingQueueEntry(String soldierType, int remainingTicks) {
		this.soldierType = soldierType;
		this.remainingTicks = remainingTicks;
	}

	@SuppressWarnings("unused")
	private TrainingQueueEntry() {
	}
}
