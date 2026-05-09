package com.zoyluo.kindom.data;

import java.util.UUID;

public class WarData {
	public UUID attacker;
	public UUID defender;
	public long declaredAtMillis;
	public long startsAtMillis;
	public long endsAtMillis;
	public int attackerCaptures = 0;
	public int defenderCaptures = 0;
	public String result = "进行中";

	public WarData(UUID attacker, UUID defender, long nowMillis) {
		this.attacker = attacker;
		this.defender = defender;
		this.declaredAtMillis = nowMillis;
		this.startsAtMillis = nowMillis + 10L * 60L * 1000L;
		this.endsAtMillis = startsAtMillis + 60L * 60L * 1000L;
	}

	public boolean isActive(long nowMillis) {
		return nowMillis >= startsAtMillis && nowMillis <= endsAtMillis;
	}

	public boolean involves(UUID kingdomId) {
		return attacker.equals(kingdomId) || defender.equals(kingdomId);
	}

	public boolean between(UUID first, UUID second) {
		return (attacker.equals(first) && defender.equals(second)) || (attacker.equals(second) && defender.equals(first));
	}

	@SuppressWarnings("unused")
	private WarData() {
	}
}
