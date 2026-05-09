package com.zoyluo.kindom.data;

public enum KingdomResource {
	WOOD("木材"),
	STONE("石料"),
	IRON("铁"),
	FOOD("粮食"),
	COIN("金币"),
	CRYSTAL("魔晶");

	private final String displayName;

	KingdomResource(String displayName) {
		this.displayName = displayName;
	}

	public String displayName() {
		return displayName;
	}
}
