package com.zoyluo.kindom.gameplay;

import com.zoyluo.kindom.data.CityBuilding;
import com.zoyluo.kindom.data.KingdomData;
import com.zoyluo.kindom.data.KingdomResource;

public record CityUpgradeCost(int wood, int stone, int iron, int food, int coin, int crystal) {
	public static CityUpgradeCost of(CityBuilding building, int nextLevel) {
		int scale = Math.max(1, nextLevel - 1);
		return switch (building) {
			case WALL -> new CityUpgradeCost(40 * scale, 220 * scale, 12 * scale, 0, 80 * scale, 0);
			case WAREHOUSE -> new CityUpgradeCost(180 * scale, 80 * scale, 0, 0, 60 * scale, 0);
			case BARRACKS -> new CityUpgradeCost(160 * scale, 100 * scale, 12 * scale, 20 * scale, 80 * scale, 0);
			case FARM -> new CityUpgradeCost(140 * scale, 60 * scale, 0, 40 * scale, 50 * scale, 0);
			case ARROW_TOWER -> new CityUpgradeCost(100 * scale, 220 * scale, 8 * scale, 0, 90 * scale, 0);
		};
	}

	public boolean canAfford(KingdomData kingdom) {
		return kingdom.get(KingdomResource.WOOD) >= wood
				&& kingdom.get(KingdomResource.STONE) >= stone
				&& kingdom.get(KingdomResource.IRON) >= iron
				&& kingdom.get(KingdomResource.FOOD) >= food
				&& kingdom.get(KingdomResource.COIN) >= coin
				&& kingdom.get(KingdomResource.CRYSTAL) >= crystal;
	}

	public void pay(KingdomData kingdom) {
		kingdom.add(KingdomResource.WOOD, -wood);
		kingdom.add(KingdomResource.STONE, -stone);
		kingdom.add(KingdomResource.IRON, -iron);
		kingdom.add(KingdomResource.FOOD, -food);
		kingdom.add(KingdomResource.COIN, -coin);
		kingdom.add(KingdomResource.CRYSTAL, -crystal);
	}

	public String describe() {
		return "木材 " + wood + "，石料 " + stone + "，铁 " + iron + "，粮食 " + food + "，金币 " + coin + "，魔晶 " + crystal;
	}
}
