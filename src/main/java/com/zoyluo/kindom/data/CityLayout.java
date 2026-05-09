package com.zoyluo.kindom.data;

import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;

public final class CityLayout {
	public static final int INITIAL_RADIUS = 50;
	public static final int CENTER_ROAD_HALF_WIDTH = 2;

	public static final BlockPos WAREHOUSE = new BlockPos(-30, 1, 22);
	public static final BlockPos BARRACKS = new BlockPos(30, 1, -24);
	public static final BlockPos FARM = new BlockPos(26, 1, 20);
	public static final BlockPos HOUSE_NORTH_WEST = new BlockPos(-30, 1, -24);
	public static final BlockPos HOUSE_WEST = new BlockPos(-18, 1, -36);

	public static final BlockPos[] WATCHTOWERS = {
			new BlockPos(40, 1, 40),
			new BlockPos(-40, 1, 40),
			new BlockPos(40, 1, -40),
			new BlockPos(-40, 1, -40)
	};

	public static final BlockPos[] ARROW_TOWER_SOURCES = {
			new BlockPos(40, 9, 40),
			new BlockPos(-40, 9, 40),
			new BlockPos(40, 9, -40),
			new BlockPos(-40, 9, -40)
	};

	private static final List<Footprint> MAX_LEVEL_FOOTPRINTS = List.of(
			new Footprint("主城议政厅", -16, 16, -16, 18),
			new Footprint("军械仓库最高级", -42, -18, 14, 33),
			new Footprint("后勤载具库", -46, -38, 6, 12),
			new Footprint("后勤燃料罐", -47, -43, 20, 24),
			new Footprint("后勤雷达杆", -48, -46, 15, 17),
			new Footprint("后勤沙袋线", -47, -47, 25, 33),
			new Footprint("城防兵营最高级", 17, 43, -32, -16),
			new Footprint("兵营训练场", 20, 40, -15, -7),
			new Footprint("农庄主田", 21, 31, 15, 25),
			new Footprint("农庄东田", 35, 45, 15, 25),
			new Footprint("农庄南田", 20, 32, 35, 45),
			new Footprint("农庄水渠", 32, 34, 8, 32),
			new Footprint("牧场", 9, 19, 30, 38),
			new Footprint("果园", -13, -3, 24, 32),
			new Footprint("大谷仓", 35, 47, 27, 33),
			new Footprint("农庄岗亭", 17, 21, 6, 10),
			new Footprint("农庄防御碉堡", 12, 18, 40, 44),
			new Footprint("东南箭塔最高级", 34, 46, 34, 46),
			new Footprint("东北箭塔最高级", 34, 46, -46, -34),
			new Footprint("西南箭塔最高级", -46, -34, 34, 46),
			new Footprint("西北箭塔最高级", -46, -34, -46, -34),
			new Footprint("西北民居", -33, -27, -27, -21),
			new Footprint("西侧民居", -21, -15, -39, -33),
			new Footprint("指挥帐篷", -18, -12, 34, 40),
			new Footprint("南门西检查站", -11, -7, 39, 43),
			new Footprint("南门东检查站", 7, 11, 39, 43),
			new Footprint("北墙西碉堡", -21, -15, -44, -40),
			new Footprint("北墙东碉堡", 15, 21, -44, -40),
			new Footprint("西墙碉堡", -46, -40, -12, -8),
			new Footprint("东墙碉堡", 40, 46, 8, 12)
	);

	private CityLayout() {
	}

	public static List<Footprint> maxLevelFootprints() {
		return MAX_LEVEL_FOOTPRINTS;
	}

	public static List<String> validateCapitalFootprints() {
		List<String> issues = new ArrayList<>();
		for (int i = 0; i < MAX_LEVEL_FOOTPRINTS.size(); i++) {
			Footprint current = MAX_LEVEL_FOOTPRINTS.get(i);
			if (current.maxAbsCoordinate() >= INITIAL_RADIUS - 1) {
				issues.add(current.name() + " 离初始城墙缓冲不足。");
			}
			if (!current.allowsCenterRoadOverlap() && current.overlapsCenterRoad()) {
				issues.add(current.name() + " 与中心十字主路重叠。");
			}
			for (int j = i + 1; j < MAX_LEVEL_FOOTPRINTS.size(); j++) {
				Footprint other = MAX_LEVEL_FOOTPRINTS.get(j);
				if (current.overlaps(other)) {
					issues.add(current.name() + " 与 " + other.name() + " 占地重叠。");
				}
			}
		}
		return issues;
	}

	public record Footprint(String name, int minX, int maxX, int minZ, int maxZ) {
		public boolean overlaps(Footprint other) {
			return Math.max(minX, other.minX) <= Math.min(maxX, other.maxX)
					&& Math.max(minZ, other.minZ) <= Math.min(maxZ, other.maxZ);
		}

		public boolean overlapsCenterRoad() {
			boolean crossesNorthSouthRoad = minX <= CENTER_ROAD_HALF_WIDTH && maxX >= -CENTER_ROAD_HALF_WIDTH;
			boolean crossesEastWestRoad = minZ <= CENTER_ROAD_HALF_WIDTH && maxZ >= -CENTER_ROAD_HALF_WIDTH;
			return crossesNorthSouthRoad || crossesEastWestRoad;
		}

		public int maxAbsCoordinate() {
			return Math.max(Math.max(Math.abs(minX), Math.abs(maxX)), Math.max(Math.abs(minZ), Math.abs(maxZ)));
		}

		public boolean allowsCenterRoadOverlap() {
			return "主城议政厅".equals(name);
		}
	}
}
