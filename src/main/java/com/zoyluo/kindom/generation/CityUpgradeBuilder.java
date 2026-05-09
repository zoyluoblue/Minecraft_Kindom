package com.zoyluo.kindom.generation;

import com.zoyluo.kindom.data.CityBuilding;
import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.data.CityLayout;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.LadderBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.Heightmap;

public final class CityUpgradeBuilder {
	private static final int SET_BLOCK_FLAGS = Block.NOTIFY_ALL;
	private static final int EXPANDED_CLEAR_HEIGHT = 42;

	private CityUpgradeBuilder() {
	}

	public static void apply(ServerWorld world, CityData city, CityBuilding building, int level) {
		BlockPos core = new BlockPos(city.x, city.y, city.z);
		switch (building) {
			case WALL -> reinforceWall(world, core.down(), city.radius(), level);
			case WAREHOUSE -> expandWarehouse(world, layoutOrigin(core, CityLayout.WAREHOUSE), level);
			case BARRACKS -> expandBarracks(world, layoutOrigin(core, CityLayout.BARRACKS), level);
			case FARM -> expandFarm(world, layoutOrigin(core, CityLayout.FARM), level);
			case ARROW_TOWER -> reinforceTowers(world, core.down(), level);
		}
	}

	private static void reinforceWall(ServerWorld world, BlockPos center, int radius, int level) {
		clearPreviousWallRings(world, center, radius);
		flattenExpandedGround(world, center, radius);
		int height = 5 + level;
		int max = radius - 1;
		for (int x = -radius; x <= max; x++) {
			for (int z = -radius; z <= max; z++) {
				boolean edge = x == -radius || x == max || z == -radius || z == max;
				boolean gate = z == max && x >= -3 && x <= 3;
				if (!edge || gate) {
					continue;
				}
				fillDown(world, center.add(x, 0, z), Blocks.STONE_BRICKS);
				for (int y = 1; y <= height; y++) {
					Block block = y == height || y == height - 2 ? Blocks.STONE_BRICK_WALL : Blocks.STONE_BRICKS;
					world.setBlockState(center.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
				}
				if ((Math.abs(x) + Math.abs(z)) % 7 == 0) {
					world.setBlockState(center.add(x, height + 1, z), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int x = -3; x <= 3; x++) {
			fillDown(world, center.add(x, 0, max), Blocks.POLISHED_ANDESITE);
		}
		buildExpandedRoads(world, center, radius);
		buildExpandedGateApproach(world, center, radius);
		buildInnerPatrolBand(world, center, radius, height);
		buildGatehouse(world, center, radius, height);
		buildFortifiedWallLayer(world, center, radius, height, level);
		buildWallBeautyLayer(world, center, radius, height, level);
		buildExpansionInfrastructure(world, center, radius, level);
		MilitaryStructureKit.buildCorePavilion(world, center, level);
	}

	private static BlockPos layoutOrigin(BlockPos core, BlockPos layoutOffset) {
		return core.add(layoutOffset.getX(), 0, layoutOffset.getZ());
	}

	private static void clearPreviousWallRings(ServerWorld world, BlockPos center, int radius) {
		for (int oldRadius = CityLayout.INITIAL_RADIUS; oldRadius < radius; oldRadius += 20) {
			clearWallRing(world, center, oldRadius);
			clearOldGatehouse(world, center, oldRadius);
		}
	}

	private static void clearWallRing(ServerWorld world, BlockPos center, int oldRadius) {
		int oldMax = oldRadius - 1;
		for (int x = -oldRadius; x <= oldMax; x++) {
			clearOldWallColumn(world, center.add(x, 0, -oldRadius), x, -oldRadius);
			clearOldWallColumn(world, center.add(x, 0, oldMax), x, oldMax);
		}
		for (int z = -oldRadius; z <= oldMax; z++) {
			clearOldWallColumn(world, center.add(-oldRadius, 0, z), -oldRadius, z);
			clearOldWallColumn(world, center.add(oldMax, 0, z), oldMax, z);
		}
	}

	private static void clearOldGatehouse(ServerWorld world, BlockPos center, int oldRadius) {
		int oldMax = oldRadius - 1;
		for (int x = -11; x <= 11; x++) {
			for (int z = oldMax - 5; z <= oldMax + 5; z++) {
				BlockPos ground = center.add(x, 0, z);
				clearVertical(world, ground.up(), 30);
				fillDown(world, ground, Math.abs(x) <= 3 ? Blocks.STONE_BRICKS : Blocks.GRASS_BLOCK);
			}
		}
	}

	private static void clearOldWallColumn(ServerWorld world, BlockPos ground, int relativeX, int relativeZ) {
		clearVertical(world, ground.up(), 22);
		Block block = isCenterRoad(relativeX, relativeZ) ? Blocks.STONE_BRICKS : Blocks.GRASS_BLOCK;
		fillDown(world, ground, block);
	}

	private static boolean isCenterRoad(int relativeX, int relativeZ) {
		return Math.abs(relativeX) <= CityLayout.CENTER_ROAD_HALF_WIDTH
				|| Math.abs(relativeZ) <= CityLayout.CENTER_ROAD_HALF_WIDTH;
	}

	private static void clearVertical(ServerWorld world, BlockPos start, int height) {
		for (int y = 0; y <= height; y++) {
			world.setBlockState(start.up(y), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void flattenExpandedGround(ServerWorld world, BlockPos center, int radius) {
		int max = radius - 1;
		for (int x = -radius; x <= max; x++) {
			for (int z = -radius; z <= max; z++) {
				if (Math.abs(x) < CityLayout.INITIAL_RADIUS && Math.abs(z) < CityLayout.INITIAL_RADIUS) {
					continue;
				}
				BlockPos ground = center.add(x, 0, z);
				clearExpandedColumn(world, ground);
				boolean edgeBand = Math.abs(x) >= radius - 3 || Math.abs(z) >= radius - 3;
				Block block = edgeBand ? Blocks.STONE_BRICKS : Blocks.GRASS_BLOCK;
				world.setBlockState(ground, block.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(ground.down(), (edgeBand ? Blocks.STONE_BRICKS : Blocks.DIRT).getDefaultState(), SET_BLOCK_FLAGS);
				fillDown(world, ground.down(2), edgeBand ? Blocks.STONE_BRICKS : Blocks.STONE);
			}
		}
	}

	private static void clearExpandedColumn(ServerWorld world, BlockPos ground) {
		int clearTop = Math.min(world.getTopYInclusive(), Math.max(surfaceY(world, ground.getX(), ground.getZ()) + 3, ground.getY() + EXPANDED_CLEAR_HEIGHT));
		for (int y = ground.getY() + 1; y <= clearTop; y++) {
			world.setBlockState(new BlockPos(ground.getX(), y, ground.getZ()), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static int surfaceY(ServerWorld world, int x, int z) {
		return world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
	}

	private static void buildExpandedRoads(ServerWorld world, BlockPos center, int radius) {
		int roadRadius = radius - 2;
		for (int i = -roadRadius; i <= roadRadius; i++) {
			for (int width = -2; width <= 2; width++) {
				Block block = Math.abs(width) == 2 ? Blocks.POLISHED_ANDESITE : (Math.floorMod(i, 5) == 0 ? Blocks.SMOOTH_STONE : Blocks.STONE_BRICKS);
				world.setBlockState(center.add(width, 0, i), block.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(center.add(i, 0, width), block.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int offset = -roadRadius + 12; offset <= roadRadius - 12; offset += 18) {
			if (Math.abs(offset) <= 8) {
				continue;
			}
			buildRoadLamp(world, center.add(4, 1, offset));
			buildRoadLamp(world, center.add(-4, 1, offset));
			buildRoadLamp(world, center.add(offset, 1, 4));
			buildRoadLamp(world, center.add(offset, 1, -4));
		}
	}

	private static void buildInnerPatrolBand(ServerWorld world, BlockPos center, int radius, int wallHeight) {
		int max = radius - 1;
		int innerMin = -radius + 4;
		int innerMax = max - 4;
		for (int x = innerMin; x <= innerMax; x++) {
			for (int z : new int[] {innerMin, innerMax}) {
				if (Math.abs(x) > radius - 16 && Math.abs(z) > radius - 16) {
					continue;
				}
				BlockPos ground = center.add(x, 0, z);
				world.setBlockState(ground, Blocks.POLISHED_ANDESITE.getDefaultState(), SET_BLOCK_FLAGS);
				if (Math.floorMod(x, 9) == 0) {
					world.setBlockState(center.add(x, wallHeight, z), Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int z = innerMin; z <= innerMax; z++) {
			for (int x : new int[] {innerMin, innerMax}) {
				if (Math.abs(x) > radius - 16 && Math.abs(z) > radius - 16) {
					continue;
				}
				BlockPos ground = center.add(x, 0, z);
				world.setBlockState(ground, Blocks.POLISHED_ANDESITE.getDefaultState(), SET_BLOCK_FLAGS);
				if (Math.floorMod(z, 9) == 0) {
					world.setBlockState(center.add(x, wallHeight, z), Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
	}

	private static void buildGatehouse(ServerWorld world, BlockPos center, int radius, int wallHeight) {
		int max = radius - 1;
		for (int x = -10; x <= 10; x++) {
			for (int z = max - 4; z <= max + 4; z++) {
				BlockPos ground = center.add(x, 0, z);
				clearVertical(world, ground.up(), wallHeight + 8);
				Block block = Math.abs(x) <= 3 ? Blocks.STONE_BRICKS : Blocks.POLISHED_ANDESITE;
				fillDown(world, ground, block);
			}
		}

		buildGateTower(world, center, -7, max, wallHeight);
		buildGateTower(world, center, 7, max, wallHeight);

		for (int x = -4; x <= 4; x++) {
			for (int z = max - 2; z <= max + 2; z++) {
				world.setBlockState(center.add(x, wallHeight + 1, z), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
				if (Math.abs(x) == 4 || Math.abs(z - max) == 2) {
					world.setBlockState(center.add(x, wallHeight + 2, z), Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
				}
				if (Math.abs(x) <= 2 && z == max) {
					world.setBlockState(center.add(x, wallHeight + 3, z), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int x = -3; x <= 3; x++) {
			for (int y = 1; y <= 4; y++) {
				world.setBlockState(center.add(x, y, max), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
			}
			for (int y = 5; y <= wallHeight; y++) {
				world.setBlockState(center.add(x, y, max), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -2; x <= 2; x++) {
			world.setBlockState(center.add(x, 0, max), Blocks.POLISHED_ANDESITE.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(x, 1, max + 4), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildGateTower(ServerWorld world, BlockPos center, int towerX, int gateZ, int wallHeight) {
		int top = wallHeight + 5;
		for (int x = towerX - 2; x <= towerX + 2; x++) {
			for (int z = gateZ - 3; z <= gateZ + 3; z++) {
				boolean edge = Math.abs(x - towerX) == 2 || Math.abs(z - gateZ) == 3;
				boolean interiorFloor = !edge && (wallHeight >= 6 && (top == wallHeight + 5));
				for (int y = 1; y <= top; y++) {
					boolean slit = edge && y >= 3 && y <= wallHeight && Math.floorMod(x + z + y, 4) == 0;
					boolean middleFloor = !edge && (y == wallHeight || y == 4);
					if (slit) {
						world.setBlockState(center.add(x, y, z), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (edge || middleFloor) {
						Block block = y >= wallHeight + 2 ? Blocks.SMOOTH_SANDSTONE : Blocks.STONE_BRICKS;
						world.setBlockState(center.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (!interiorFloor) {
						world.setBlockState(center.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
				world.setBlockState(center.add(x, top + 1, z), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
				if (Math.abs(x - towerX) <= 1 && Math.abs(z - gateZ) <= 1) {
					world.setBlockState(center.add(x, top + 2, z), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int y = 1; y <= top; y++) {
			world.setBlockState(center.add(towerX, y, gateZ - 2), Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(towerX, y, gateZ - 3), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(center.add(towerX, 2, gateZ + 1), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(towerX, wallHeight + 1, gateZ + 1), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(towerX, top + 3, gateZ), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(towerX, wallHeight + 1, gateZ + 4), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
	}

	private static void buildFortifiedWallLayer(ServerWorld world, BlockPos center, int radius, int wallHeight, int level) {
		int northZ = -radius + 8;
		int southZ = radius - 10;
		if (level >= 2) {
			MilitaryStructureKit.buildBunker(world, center.add(-22, 1, northZ), Direction.SOUTH, 4, 3);
			MilitaryStructureKit.buildBunker(world, center.add(22, 1, northZ), Direction.SOUTH, 4, 3);
			MilitaryStructureKit.buildBunker(world, center.add(-radius + 8, 1, -16), Direction.EAST, 4, 3);
			MilitaryStructureKit.buildBunker(world, center.add(radius - 9, 1, 16), Direction.WEST, 4, 3);
			MilitaryStructureKit.buildSandbagLine(world, center.add(-24, 1, southZ), Direction.EAST, 18);
			MilitaryStructureKit.buildSandbagLine(world, center.add(7, 1, southZ), Direction.EAST, 18);
		}
		if (level >= 3) {
			MilitaryStructureKit.buildTrenchLine(world, center.add(-34, 1, northZ + 10), Direction.EAST, 28);
			MilitaryStructureKit.buildTrenchLine(world, center.add(8, 1, northZ + 10), Direction.EAST, 28);
			MilitaryStructureKit.buildTrenchLine(world, center.add(-34, 1, southZ - 10), Direction.EAST, 28);
			MilitaryStructureKit.buildTrenchLine(world, center.add(8, 1, southZ - 10), Direction.EAST, 28);
			MilitaryStructureKit.buildRadarMast(world, center.add(14, 1, northZ + 4), Math.min(14, wallHeight + 6));
		}
		if (level >= 4) {
			MilitaryStructureKit.buildCommandTent(world, center.add(-18, 1, southZ - 8), Direction.SOUTH);
			MilitaryStructureKit.buildCommandTent(world, center.add(18, 1, southZ - 8), Direction.SOUTH);
		}
	}

	private static void buildWallBeautyLayer(ServerWorld world, BlockPos center, int radius, int wallHeight, int level) {
		int max = radius - 1;
		int innerMin = -radius + 3;
		int innerMax = max - 3;
		for (int i = innerMin; i <= innerMax; i++) {
			buildInnerDefenseWallSegment(world, center.add(i, 1, innerMin), i, innerMin, wallHeight);
			buildInnerDefenseWallSegment(world, center.add(i, 1, innerMax), i, innerMax, wallHeight);
			buildInnerDefenseWallSegment(world, center.add(innerMin, 1, i), innerMin, i, wallHeight);
			buildInnerDefenseWallSegment(world, center.add(innerMax, 1, i), innerMax, i, wallHeight);
			buildWallTopPatrolTile(world, center.add(i, wallHeight, -radius + 1));
			buildWallTopPatrolTile(world, center.add(i, wallHeight, max - 1));
			buildWallTopPatrolTile(world, center.add(-radius + 1, wallHeight, i));
			buildWallTopPatrolTile(world, center.add(max - 1, wallHeight, i));
			if (Math.floorMod(i, 12) == 0) {
				buildWallBrazier(world, center.add(i, wallHeight + 1, -radius + 1));
				buildWallBrazier(world, center.add(i, wallHeight + 1, max - 1));
				buildWallBrazier(world, center.add(-radius + 1, wallHeight + 1, i));
				buildWallBrazier(world, center.add(max - 1, wallHeight + 1, i));
			}
		}
		for (int offset : new int[] {-radius / 2, 0, radius / 2}) {
			if (offset != 0) {
				buildWallMidWatchPost(world, center.add(offset, 1, -radius + 2), Direction.SOUTH, wallHeight, level);
				buildWallMidWatchPost(world, center.add(offset, 1, max - 2), Direction.NORTH, wallHeight, level);
				buildWallMidWatchPost(world, center.add(-radius + 2, 1, offset), Direction.EAST, wallHeight, level);
				buildWallMidWatchPost(world, center.add(max - 2, 1, offset), Direction.WEST, wallHeight, level);
			}
		}
		buildCornerKeep(world, center.add(-radius + 4, 1, -radius + 4), wallHeight, Direction.SOUTH);
		buildCornerKeep(world, center.add(max - 4, 1, -radius + 4), wallHeight, Direction.SOUTH);
		buildCornerKeep(world, center.add(-radius + 4, 1, max - 4), wallHeight, Direction.NORTH);
		buildCornerKeep(world, center.add(max - 4, 1, max - 4), wallHeight, Direction.NORTH);
		buildGateGuardRoom(world, center.add(-12, 1, max - 4), Direction.SOUTH);
		buildGateGuardRoom(world, center.add(12, 1, max - 4), Direction.SOUTH);
		buildWallSupplyNiche(world, center.add(-radius + 7, 1, 0), Direction.EAST);
		buildWallSupplyNiche(world, center.add(max - 7, 1, 0), Direction.WEST);
		buildWallSupplyNiche(world, center.add(0, 1, -radius + 7), Direction.SOUTH);
		buildWallSupplyNiche(world, center.add(0, 1, max - 7), Direction.NORTH);
		buildOuterMoatAndPalisade(world, center, radius, level);
	}

	private static void buildInnerDefenseWallSegment(ServerWorld world, BlockPos pos, int relativeX, int relativeZ, int wallHeight) {
		boolean centerRoad = isCenterRoad(relativeX, relativeZ);
		if (centerRoad) {
			return;
		}
		world.setBlockState(pos, Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
		if (Math.floorMod(relativeX + relativeZ, 3) == 0) {
			world.setBlockState(pos.up(), Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
		}
		if (Math.floorMod(Math.abs(relativeX) + Math.abs(relativeZ), 11) == 0) {
			world.setBlockState(pos.up(Math.max(2, wallHeight / 2)), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildWallTopPatrolTile(ServerWorld world, BlockPos pos) {
		world.setBlockState(pos, Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(pos.offset(Direction.NORTH), Blocks.POLISHED_ANDESITE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(pos.offset(Direction.SOUTH), Blocks.POLISHED_ANDESITE.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildWallBrazier(ServerWorld world, BlockPos pos) {
		world.setBlockState(pos, Blocks.COBBLESTONE_WALL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(pos.up(), Blocks.CAMPFIRE.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildWallMidWatchPost(ServerWorld world, BlockPos origin, Direction facing, int wallHeight, int level) {
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				for (int y = 0; y <= wallHeight + 2; y++) {
					boolean edge = Math.abs(x) == 2 || Math.abs(z) == 2;
					boolean door = z == 2 && Math.abs(x) <= 1 && y <= 2;
					if (edge && !door) {
						Block block = y > wallHeight ? Blocks.DEEPSLATE_BRICKS : Blocks.STONE_BRICKS;
						world.setBlockState(origin.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (y == wallHeight) {
						world.setBlockState(origin.add(x, y, z), Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (y > 0) {
						world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		world.setBlockState(origin.add(0, wallHeight + 3, 0), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 2, 3), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, facing), SET_BLOCK_FLAGS);
		if (level >= 3) {
			world.setBlockState(origin.add(0, wallHeight + 1, 0), Blocks.DISPENSER.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildCornerKeep(ServerWorld world, BlockPos origin, int wallHeight, Direction bannerFacing) {
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				for (int y = 0; y <= wallHeight + 4; y++) {
					boolean edge = Math.abs(x) == 3 || Math.abs(z) == 3;
					if (edge || y == wallHeight) {
						Block block = y > wallHeight + 1 ? Blocks.DEEPSLATE_BRICKS : Blocks.STONE_BRICKS;
						world.setBlockState(origin.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (y > 0) {
						world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		for (int y = 1; y <= wallHeight + 3; y++) {
			world.setBlockState(origin.add(0, y, -2), Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(0, y, -3), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, wallHeight + 5, 0), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, wallHeight + 1, 4), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, bannerFacing), SET_BLOCK_FLAGS);
	}

	private static void buildGateGuardRoom(ServerWorld world, BlockPos origin, Direction facing) {
		for (int x = -3; x <= 3; x++) {
			for (int z = -2; z <= 2; z++) {
				for (int y = 0; y <= 4; y++) {
					boolean edge = Math.abs(x) == 3 || Math.abs(z) == 2;
					boolean door = z == 2 && Math.abs(x) <= 1 && y <= 2;
					if (edge && !door) {
						world.setBlockState(origin.add(x, y, z), (y == 4 ? Blocks.RED_TERRACOTTA : Blocks.STONE_BRICKS).getDefaultState(), SET_BLOCK_FLAGS);
					} else if (y > 0) {
						world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		world.setBlockState(origin.add(-1, 0, 0), Blocks.LECTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 0), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 2, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 3, 3), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, facing), SET_BLOCK_FLAGS);
	}

	private static void buildWallSupplyNiche(ServerWorld world, BlockPos origin, Direction facing) {
		world.setBlockState(origin, Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(2), Blocks.FLETCHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.offset(facing), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildOuterMoatAndPalisade(ServerWorld world, BlockPos center, int radius, int level) {
		int max = radius - 1;
		for (int i = -radius + 8; i <= max - 8; i += 5) {
			for (BlockPos pos : new BlockPos[] {
					center.add(i, 0, -radius - 2),
					center.add(i, 0, max + 2),
					center.add(-radius - 2, 0, i),
					center.add(max + 2, 0, i)
			}) {
				world.setBlockState(pos, Blocks.WATER.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(pos.down(), Blocks.STONE.getDefaultState(), SET_BLOCK_FLAGS);
			}
			if (level >= 3) {
				world.setBlockState(center.add(i, 1, -radius - 4), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(center.add(i, 1, max + 4), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(center.add(-radius - 4, 1, i), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(center.add(max + 4, 1, i), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
	}

	private static void buildExpansionInfrastructure(ServerWorld world, BlockPos center, int radius, int level) {
		int previousRadius = Math.max(CityLayout.INITIAL_RADIUS, radius - 20);
		int inner = previousRadius + 5;
		int outer = radius - 12;
		if (outer <= inner) {
			return;
		}
		BlockPos[] slots = new BlockPos[] {
				center.add(-inner, 1, -outer),
				center.add(inner, 1, -outer + 6),
				center.add(-outer + 5, 1, inner),
				center.add(outer - 5, 1, inner + 4),
				center.add(-outer, 1, -10 - level * 2),
				center.add(outer - 1, 1, 12 + level * 2),
				center.add(-14 - level * 2, 1, outer - 2),
				center.add(16 + level * 2, 1, outer - 5)
		};
		for (int i = 0; i < slots.length; i++) {
			int variant = Math.floorMod(slots[i].getX() * 31 + slots[i].getZ() * 17 + level + i, 4);
			switch (variant) {
				case 0 -> buildExpansionSupplyShed(world, slots[i], i % 2 == 0 ? Direction.SOUTH : Direction.NORTH);
				case 1 -> buildExpansionLampPlaza(world, slots[i]);
				case 2 -> buildExpansionMusteringGround(world, slots[i], i % 2 == 0 ? Direction.EAST : Direction.WEST);
				default -> buildExpansionWaterPoint(world, slots[i]);
			}
		}
	}

	private static void buildExpansionSupplyShed(ServerWorld world, BlockPos origin, Direction facing) {
		for (int x = -3; x <= 3; x++) {
			for (int z = -2; z <= 2; z++) {
				BlockPos ground = origin.add(x, -1, z);
				fillDown(world, ground, Blocks.STONE_BRICKS);
				boolean edge = Math.abs(x) == 3 || Math.abs(z) == 2;
				boolean door = z == 2 && Math.abs(x) <= 1;
				for (int y = 0; y <= 4; y++) {
					if (edge && !(door && y <= 2)) {
						world.setBlockState(origin.add(x, y, z), (y == 4 ? Blocks.GREEN_TERRACOTTA : Blocks.SMOOTH_STONE).getDefaultState(), SET_BLOCK_FLAGS);
					} else if (y > 0) {
						world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		world.setBlockState(origin.add(-1, 0, 0), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 0), Blocks.CRAFTING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 2, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 3, 3), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, facing), SET_BLOCK_FLAGS);
		KindomCityGenerator.placeCustomSign(world, origin.add(0, 0, 4), 0, "补给棚", "扩建基建");
	}

	private static void buildExpansionLampPlaza(ServerWorld world, BlockPos origin) {
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				BlockPos ground = origin.add(x, -1, z);
				fillDown(world, ground, Math.abs(x) == 3 || Math.abs(z) == 3 ? Blocks.STONE_BRICKS : Blocks.SMOOTH_STONE);
			}
		}
		buildRoadLamp(world, origin.add(-2, 0, -2));
		buildRoadLamp(world, origin.add(2, 0, -2));
		buildRoadLamp(world, origin.add(-2, 0, 2));
		buildRoadLamp(world, origin.add(2, 0, 2));
		world.setBlockState(origin.add(0, -1, 0), Blocks.WATER.getDefaultState(), SET_BLOCK_FLAGS);
		for (Direction direction : Direction.Type.HORIZONTAL) {
			world.setBlockState(origin.offset(direction), Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
		}
		KindomCityGenerator.placeCustomSign(world, origin.add(0, 0, 4), 0, "灯光小广场", "巡逻照明");
	}

	private static void buildExpansionMusteringGround(ServerWorld world, BlockPos origin, Direction direction) {
		for (int x = -4; x <= 4; x++) {
			for (int z = -3; z <= 3; z++) {
				BlockPos ground = origin.add(x, -1, z);
				fillDown(world, ground, Math.abs(x) == 4 || Math.abs(z) == 3 ? Blocks.COARSE_DIRT : Blocks.SMOOTH_STONE);
			}
		}
		MilitaryStructureKit.buildSandbagLine(world, origin.add(-4, 0, 4), Direction.EAST, 9);
		for (int x = -2; x <= 2; x += 2) {
			world.setBlockState(origin.add(x, 0, 2), Blocks.TARGET.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.offset(direction.rotateYClockwise(), 5), Blocks.RED_BANNER.getDefaultState(), SET_BLOCK_FLAGS);
		buildRoadLamp(world, origin.offset(direction.rotateYCounterclockwise(), 5));
		KindomCityGenerator.placeCustomSign(world, origin.add(0, 0, 5), 0, "集合训练场", "扩建基建");
	}

	private static void buildExpansionWaterPoint(ServerWorld world, BlockPos origin) {
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				BlockPos ground = origin.add(x, -1, z);
				fillDown(world, ground, Math.abs(x) == 2 || Math.abs(z) == 2 ? Blocks.STONE_BRICKS : Blocks.SMOOTH_SANDSTONE);
			}
		}
		world.setBlockState(origin.add(0, -1, 0), Blocks.WATER.getDefaultState(), SET_BLOCK_FLAGS);
		for (int y = 0; y <= 3; y++) {
			world.setBlockState(origin.add(-2, y, -2), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(2, y, -2), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int x = -2; x <= 2; x++) {
			world.setBlockState(origin.add(x, 4, -2), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, 3, -2), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		KindomCityGenerator.placeCustomSign(world, origin.add(0, 0, 3), 0, "取水点", "后勤补给");
	}

	private static void buildRoadLamp(ServerWorld world, BlockPos origin) {
		world.setBlockState(origin, Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(2), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(3), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildExpandedGateApproach(ServerWorld world, BlockPos center, int radius) {
		int max = radius - 1;
		for (int distance = 0; distance <= 18; distance++) {
			int yOffset = -Math.min(4, distance / 4);
			int z = max + distance;
			int width = distance < 10 ? 4 : 3;
			for (int x = -width; x <= width; x++) {
				BlockPos top = center.add(x, yOffset, z);
				clearExpandedColumn(world, new BlockPos(top.getX(), top.getY(), top.getZ()));
				boolean edge = Math.abs(x) == width;
				Block block = edge ? Blocks.STONE_BRICKS : (distance % 4 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE);
				world.setBlockState(top, block.getDefaultState(), SET_BLOCK_FLAGS);
				fillDown(world, top.down(), edge ? Blocks.STONE_BRICKS : Blocks.STONE);
				if (edge && distance % 4 == 0) {
					world.setBlockState(top.up(), Blocks.COBBLESTONE_WALL.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
	}

	private static void expandWarehouse(ServerWorld world, BlockPos origin, int level) {
		int halfX = 5 + level * 2;
		int halfZ = 4 + level;
		int wallHeight = 4 + level * 2;
		MilitaryStructureKit.buildLogisticsDepot(world, origin, halfX, halfZ, wallHeight, level);
		for (int floor = 0; floor < level; floor++) {
			int y = floor * 3;
			for (int z = -halfZ + 2; z <= halfZ - 2; z++) {
				world.setBlockState(origin.add(-halfX + 2, y, z), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(origin.add(halfX - 2, y, z), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
			}
			world.setBlockState(origin.add(0, y, -halfZ + 2), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(0, y + 1, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		}
		buildWarehouseDock(world, origin, halfX, halfZ, level);
		buildWarehouseGallery(world, origin, halfX, halfZ, wallHeight, level);
		buildWarehouseMilitaryYard(world, origin, level);
		buildWarehouseCivicEnhancements(world, origin, halfX, halfZ, wallHeight, level);
	}

	private static void expandBarracks(ServerWorld world, BlockPos origin, int level) {
		int halfX = 6 + level * 2;
		int halfZ = 4 + level;
		int wallHeight = 5 + level * 2;
		MilitaryStructureKit.buildBarracksBlock(world, origin, halfX, halfZ, wallHeight, level);
		world.setBlockState(origin.add(-halfX + 2, 0, 1), Blocks.SMITHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-halfX + 4, 0, 1), Blocks.GRINDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(halfX - 2, 0, 1), Blocks.FLETCHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(halfX - 4, 0, 1), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
		buildBarracksTrainingCourt(world, origin.add(0, 0, halfZ + 5), halfX, level);
		buildBarracksFacade(world, origin, halfX, halfZ, wallHeight, level);
		buildBarracksMilitaryTraining(world, origin, halfZ, level);
		buildBarracksCivicEnhancements(world, origin, halfX, halfZ, wallHeight, level);
	}

	private static void expandFarm(ServerWorld world, BlockPos origin, int level) {
		buildFarmPlot(world, origin, 5, 5, 0);
		buildIrrigationCanal(world, origin.add(7, 0, 0), 12);
		buildFarmWindmill(world, origin.add(-9, 0, -10), 6 + level);
		if (level >= 2) {
			buildFarmPlot(world, origin.add(14, 0, 0), 5, 5, 2);
			buildPasture(world, origin.add(-12, 0, 14), 5, 4);
			buildLargeBarn(world, origin.add(15, 0, 10), 2);
		}
		if (level >= 3) {
			buildFarmPlot(world, origin.add(0, 0, 20), 6, 5, 4);
			buildOrchard(world, origin.add(-34, 0, 8), 5, 4);
			buildLargeBarn(world, origin.add(15, 0, 10), 3);
		}
		buildFarmDetailLayer(world, origin, level);
		buildFarmDefenseDetails(world, origin, level);
	}

	private static void buildWarehouseDock(ServerWorld world, BlockPos origin, int halfX, int halfZ, int level) {
		for (int x = -halfX + 1; x <= halfX - 1; x++) {
			for (int z = halfZ + 1; z <= halfZ + 4; z++) {
				BlockPos ground = origin.add(x, -1, z);
				fillDown(world, ground, Math.abs(x) == halfX - 1 ? Blocks.STONE_BRICKS : Blocks.SMOOTH_STONE);
			}
		}
		if (level >= 3) {
			for (int y = 0; y <= 4; y++) {
				world.setBlockState(origin.add(-halfX, y, halfZ + 4), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
			}
			world.setBlockState(origin.add(-halfX + 1, 4, halfZ + 4), Blocks.CHAIN.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(-halfX + 1, 3, halfZ + 4), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildWarehouseGallery(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight, int level) {
		for (int x = -halfX + 1; x <= halfX - 1; x++) {
			if (x % 2 == 0) {
				world.setBlockState(origin.add(x, wallHeight + 1, halfZ + 1), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -halfX + 3; x <= halfX - 3; x += 4) {
			world.setBlockState(origin.add(x, wallHeight + 2, halfZ + 2), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		}
		if (level >= 2) {
			for (int z = -halfZ + 1; z <= halfZ - 1; z += 3) {
				world.setBlockState(origin.add(-halfX + 1, 1, z), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(origin.add(halfX - 1, 1, z), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		if (level >= 3) {
			world.setBlockState(origin.add(0, wallHeight + 5, 0), Blocks.LIGHTNING_ROD.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildWarehouseMilitaryYard(ServerWorld world, BlockPos origin, int level) {
		MilitaryStructureKit.buildFuelTank(world, origin.add(-15, 0, 0), 4 + level);
		if (level >= 2) {
			MilitaryStructureKit.buildVehicleDepot(world, origin.add(-12, 0, -13), Direction.SOUTH);
		}
		if (level >= 3) {
			MilitaryStructureKit.buildSandbagLine(world, origin.add(-17, 1, 3), Direction.SOUTH, 9);
			MilitaryStructureKit.buildRadarMast(world, origin.add(-17, 1, -6), 9);
		}
	}

	private static void buildWarehouseCivicEnhancements(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight, int level) {
		for (int floor = 1; floor <= Math.min(3, level + 1); floor++) {
			int y = Math.min(wallHeight - 1, floor * 3);
			for (int x = -halfX + 4; x <= halfX - 4; x += 4) {
				world.setBlockState(origin.add(x, y, -halfZ + 1), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(origin.add(x, y + 1, -halfZ + 1), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(origin.add(x, y, halfZ - 1), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(origin.add(x, y + 1, halfZ - 1), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		buildWarehouseResourceZone(world, origin.add(-halfX + 3, 0, -halfZ + 2), Blocks.OAK_LOG, "木材区");
		buildWarehouseResourceZone(world, origin.add(-halfX + 3, 0, 0), Blocks.STONE_BRICKS, "石料区");
		buildWarehouseResourceZone(world, origin.add(-halfX + 3, 0, halfZ - 2), Blocks.HAY_BLOCK, "粮食区");
		buildWarehouseResourceZone(world, origin.add(halfX - 3, 0, -halfZ + 2), Blocks.IRON_BLOCK, "铁矿区");
		buildWarehouseResourceZone(world, origin.add(halfX - 3, 0, halfZ - 2), Blocks.GOLD_BLOCK, "金币区");
		world.setBlockState(origin.add(0, 0, -halfZ + 1), Blocks.LECTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, -halfZ + 1), Blocks.CARTOGRAPHY_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(2, 0, -halfZ + 1), Blocks.BELL.getDefaultState(), SET_BLOCK_FLAGS);
		for (int y = 1; y <= wallHeight + 3; y++) {
			world.setBlockState(origin.add(-1, y, 0), Blocks.CHAIN.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(-1, 1, 0), Blocks.OAK_PLANKS.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-halfX - 2, 0, halfZ + 4), Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-halfX - 3, 0, halfZ + 4), Blocks.ANVIL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(halfX + 1, 0, -halfZ - 1), Blocks.IRON_TRAPDOOR.getDefaultState(), SET_BLOCK_FLAGS);
		KindomCityGenerator.placeCustomSign(world, origin.add(halfX + 1, 0, -halfZ - 2), 8, "地下粮仓", "冷藏入口");
		world.setBlockState(origin.add(0, wallHeight + 3, -halfZ), Blocks.BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, wallHeight + 4, -halfZ), Blocks.CAMPFIRE.getDefaultState(), SET_BLOCK_FLAGS);
		KindomCityGenerator.placeCustomSign(world, origin.add(0, 0, halfZ + 6), 0, "军械仓库", "资源与补给");
	}

	private static void buildWarehouseResourceZone(ServerWorld world, BlockPos origin, Block block, String label) {
		world.setBlockState(origin, block.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 0), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
		KindomCityGenerator.placeCustomSign(world, origin.add(0, 0, 2), 0, label, "分类储备");
	}

	private static void buildBarracksTrainingCourt(ServerWorld world, BlockPos origin, int halfX, int level) {
		int width = Math.max(7, halfX - 2);
		for (int x = -width; x <= width; x++) {
			for (int z = -3; z <= 5; z++) {
				BlockPos ground = origin.add(x, -1, z);
				boolean edge = Math.abs(x) == width || z == 5;
				fillDown(world, ground, edge ? Blocks.COARSE_DIRT : Blocks.SMOOTH_STONE);
				if (edge) {
					world.setBlockState(ground.up(), Blocks.SPRUCE_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int x = -width + 2; x <= width - 2; x += 4) {
			world.setBlockState(origin.add(x, -1, 4), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, 0, 4), Blocks.TARGET.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int x = -width + 1; x <= width - 1; x += 6) {
			world.setBlockState(origin.add(x, 0, -2), Blocks.RED_BANNER.getDefaultState(), SET_BLOCK_FLAGS);
		}
		if (level >= 3) {
			world.setBlockState(origin.add(0, 0, -1), Blocks.ANVIL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(2, 0, -1), Blocks.BLAST_FURNACE.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildBarracksFacade(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight, int level) {
		for (int x = -halfX; x <= halfX; x += 4) {
			world.setBlockState(origin.add(x, wallHeight + 1, halfZ + 1), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, wallHeight + 2, halfZ + 1), Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(-halfX - 1, 2, halfZ), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.WEST), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(halfX + 1, 2, halfZ), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.EAST), SET_BLOCK_FLAGS);
		if (level >= 2) {
			for (int x = -halfX + 2; x <= halfX - 2; x += 4) {
				world.setBlockState(origin.add(x, 0, halfZ + 2), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		if (level >= 3) {
			world.setBlockState(origin.add(0, wallHeight + 4, halfZ), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildBarracksMilitaryTraining(ServerWorld world, BlockPos origin, int halfZ, int level) {
		BlockPos trench = origin.add(-9, 0, halfZ + 5);
		MilitaryStructureKit.buildTrenchLine(world, trench, Direction.EAST, 18);
		if (level >= 2) {
			MilitaryStructureKit.buildSandbagLine(world, origin.add(-10, 1, halfZ + 9), Direction.EAST, 20);
		}
		if (level >= 3) {
			MilitaryStructureKit.buildBunker(world, origin.add(-13, 0, halfZ + 10), Direction.SOUTH, 3, 2);
			MilitaryStructureKit.buildBunker(world, origin.add(13, 0, halfZ + 10), Direction.SOUTH, 3, 2);
		}
	}

	private static void buildBarracksCivicEnhancements(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight, int level) {
		int commandY = Math.min(wallHeight - 2, 4);
		for (int x = -halfX + 3; x <= halfX - 3; x += 3) {
			world.setBlockState(origin.add(x, commandY, -halfZ + 1), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, commandY + 1, -halfZ + 1), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, commandY, -halfZ + 2), Blocks.CARTOGRAPHY_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, commandY, -halfZ + 2), Blocks.LECTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-1, commandY, -halfZ + 2), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-halfX + 2, commandY, 0), Blocks.SMITHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-halfX + 4, commandY, 0), Blocks.ANVIL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(halfX - 2, commandY, 0), Blocks.FLETCHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(halfX - 4, commandY, 0), Blocks.GRINDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
		for (int x = -4; x <= 4; x += 2) {
			world.setBlockState(origin.add(x, 0, halfZ + 8), Blocks.RED_CARPET.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, 0, halfZ + 10), Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(halfX + 5, 0, halfZ + 8), Blocks.CAMPFIRE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(halfX + 4, 0, halfZ + 8), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
		buildSparringRing(world, origin.add(0, 0, halfZ + 8));
		world.setBlockState(origin.add(-2, 0, -halfZ - 1), Blocks.IRON_TRAPDOOR.getDefaultState(), SET_BLOCK_FLAGS);
		KindomCityGenerator.placeCustomSign(world, origin.add(-2, 0, -halfZ - 2), 8, "地下武器库", "装备储备");
		if (level >= 3) {
			world.setBlockState(origin.add(halfX - 3, commandY, -halfZ + 3), Blocks.BOOKSHELF.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(halfX - 4, commandY, -halfZ + 3), Blocks.DARK_OAK_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.WEST), SET_BLOCK_FLAGS);
			KindomCityGenerator.placeCustomSign(world, origin.add(halfX - 5, 0, -halfZ + 4), 12, "军官办公室", "作战命令");
		}
	}

	private static void buildSparringRing(ServerWorld world, BlockPos origin) {
		for (int x = -4; x <= 4; x++) {
			for (int z = -4; z <= 4; z++) {
				boolean edge = Math.abs(x) == 4 || Math.abs(z) == 4;
				world.setBlockState(origin.add(x, -1, z), (edge ? Blocks.COARSE_DIRT : Blocks.SMOOTH_STONE).getDefaultState(), SET_BLOCK_FLAGS);
				if (edge && Math.floorMod(x + z, 2) == 0) {
					world.setBlockState(origin.add(x, 0, z), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		KindomCityGenerator.placeCustomSign(world, origin.add(0, 0, 5), 0, "格斗训练圈", "近战操练");
	}

	private static void buildFarmDetailLayer(ServerWorld world, BlockPos origin, int level) {
		buildScarecrow(world, origin.add(-3, 0, -3));
		buildScarecrow(world, origin.add(17, 0, 2));
		for (int z = -6; z <= 22; z += 7) {
			world.setBlockState(origin.add(6, 0, z), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(8, 0, z), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
		}
		if (level >= 2) {
			for (int x = 6; x <= 18; x += 4) {
				world.setBlockState(origin.add(x, 0, 28), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		if (level >= 3) {
			buildFarmLamp(world, origin.add(-20, 0, 8));
			buildFarmLamp(world, origin.add(-4, 0, 26));
		}
	}

	private static void buildFarmDefenseDetails(ServerWorld world, BlockPos origin, int level) {
		if (level >= 2) {
			MilitaryStructureKit.buildSandbagLine(world, origin.add(-9, 1, -10), Direction.EAST, 9);
			MilitaryStructureKit.buildCheckpointBooth(world, origin.add(-7, 0, -12), Direction.EAST);
		}
		if (level >= 3) {
			MilitaryStructureKit.buildBunker(world, origin.add(-11, 0, 22), Direction.EAST, 3, 2);
		}
	}

	private static void buildFarmPlot(ServerWorld world, BlockPos origin, int halfX, int halfZ, int waterOffset) {
		for (int x = -halfX; x <= halfX; x++) {
			for (int z = -halfZ; z <= halfZ; z++) {
				boolean edge = Math.abs(x) == halfX || Math.abs(z) == halfZ;
				BlockPos ground = origin.add(x, -1, z);
				clearFarmColumn(world, ground.up(), 2);
				fillDown(world, ground, edge ? Blocks.GRASS_BLOCK : Blocks.DIRT);
				if (edge) {
					world.setBlockState(ground, Blocks.GRASS_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
					world.setBlockState(ground.up(), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				} else if (Math.floorMod(x + z + waterOffset, 7) == 0) {
					world.setBlockState(ground, Blocks.WATER.getDefaultState(), SET_BLOCK_FLAGS);
				} else {
					world.setBlockState(ground, Blocks.FARMLAND.getDefaultState(), SET_BLOCK_FLAGS);
					world.setBlockState(ground.up(), Blocks.WHEAT.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		world.setBlockState(origin.add(-halfX, 0, 0), Blocks.OAK_FENCE_GATE.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildPasture(ServerWorld world, BlockPos origin, int halfX, int halfZ) {
		for (int x = -halfX; x <= halfX; x++) {
			for (int z = -halfZ; z <= halfZ; z++) {
				boolean edge = Math.abs(x) == halfX || Math.abs(z) == halfZ;
				BlockPos ground = origin.add(x, -1, z);
				clearFarmColumn(world, ground.up(), 2);
				fillDown(world, ground, Blocks.GRASS_BLOCK);
				world.setBlockState(ground, Blocks.GRASS_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
				if (edge) {
					world.setBlockState(ground.up(), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				} else if ((x + z) % 5 == 0) {
					world.setBlockState(ground.up(), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		world.setBlockState(origin.add(-halfX, 0, 0), Blocks.OAK_FENCE_GATE.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildOrchard(ServerWorld world, BlockPos origin, int halfX, int halfZ) {
		for (int x = -halfX; x <= halfX; x++) {
			for (int z = -halfZ; z <= halfZ; z++) {
				boolean edge = Math.abs(x) == halfX || Math.abs(z) == halfZ;
				BlockPos ground = origin.add(x, -1, z);
				clearFarmColumn(world, ground.up(), 5);
				fillDown(world, ground, Blocks.GRASS_BLOCK);
				world.setBlockState(ground, Blocks.GRASS_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
				if (edge) {
					world.setBlockState(ground.up(), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				} else if (x % 4 == 0 && z % 4 == 0) {
					world.setBlockState(ground.up(), Blocks.OAK_LOG.getDefaultState(), SET_BLOCK_FLAGS);
					world.setBlockState(ground.up(2), Blocks.OAK_LOG.getDefaultState(), SET_BLOCK_FLAGS);
					for (int dx = -1; dx <= 1; dx++) {
						for (int dz = -1; dz <= 1; dz++) {
							world.setBlockState(ground.add(dx, 3, dz), Blocks.OAK_LEAVES.getDefaultState(), SET_BLOCK_FLAGS);
						}
					}
				}
			}
		}
		world.setBlockState(origin.add(-halfX, 0, 0), Blocks.OAK_FENCE_GATE.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildIrrigationCanal(ServerWorld world, BlockPos origin, int length) {
		for (int z = -length; z <= length; z++) {
			for (int x = -1; x <= 1; x++) {
				BlockPos ground = origin.add(x, -1, z);
				fillDown(world, ground, Math.abs(x) == 1 ? Blocks.SMOOTH_SANDSTONE : Blocks.DIRT);
				world.setBlockState(ground, Math.abs(x) == 1 ? Blocks.SMOOTH_SANDSTONE.getDefaultState() : Blocks.WATER.getDefaultState(), SET_BLOCK_FLAGS);
			}
			if (Math.floorMod(z, 8) == 0) {
				for (int x = -2; x <= 2; x++) {
					world.setBlockState(origin.add(x, 0, z), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
	}

	private static void buildLargeBarn(ServerWorld world, BlockPos origin, int level) {
		int halfX = 3 + level;
		int halfZ = 3;
		int height = 3 + level;
		for (int x = -halfX; x <= halfX; x++) {
			for (int z = -halfZ; z <= halfZ; z++) {
				BlockPos ground = origin.add(x, -1, z);
				fillDown(world, ground, Blocks.STONE_BRICKS);
				world.setBlockState(ground, Blocks.POLISHED_ANDESITE.getDefaultState(), SET_BLOCK_FLAGS);
				for (int y = 0; y <= height + 2; y++) {
					boolean edge = Math.abs(x) == halfX || Math.abs(z) == halfZ;
					boolean doorway = z == -halfZ && Math.abs(x) <= 1 && y <= 2;
					if (edge && !doorway && y <= height) {
						Block block = y == 0 ? Blocks.STONE_BRICKS : Blocks.STRIPPED_OAK_LOG;
						world.setBlockState(origin.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (y == height + 1 && Math.abs(x) <= halfX + 1 && Math.abs(z) <= halfZ + 1) {
						world.setBlockState(origin.add(x, y, z), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
					} else {
						world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		world.setBlockState(origin.add(-1, 0, 0), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 0), Blocks.COMPOSTER.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 1, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		for (int x = -halfX; x <= halfX; x += 2) {
			world.setBlockState(origin.add(x, height + 2, 0), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, 2, -halfZ - 1), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.NORTH), SET_BLOCK_FLAGS);
	}

	private static void buildFarmWindmill(ServerWorld world, BlockPos origin, int height) {
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				BlockPos ground = origin.add(x, -1, z);
				fillDown(world, ground, Blocks.STONE_BRICKS);
				world.setBlockState(ground, Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int y = 0; y <= height; y++) {
			world.setBlockState(origin.add(0, y, 0), y < 3 ? Blocks.QUARTZ_PILLAR.getDefaultState() : Blocks.OAK_LOG.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				if (Math.abs(x) == 2 || Math.abs(z) == 2) {
					world.setBlockState(origin.add(x, 3, z), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		world.setBlockState(origin.add(0, height + 1, 0), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
		int bladeY = Math.max(5, height - 1);
		for (int i = 1; i <= 4; i++) {
			world.setBlockState(origin.add(i, bladeY, 0), Blocks.WHITE_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(-i, bladeY, 0), Blocks.WHITE_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(0, bladeY + i, 0), Blocks.WHITE_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(0, bladeY - i, 0), Blocks.WHITE_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildScarecrow(ServerWorld world, BlockPos origin) {
		world.setBlockState(origin, Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(2), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-1, 2, 0), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 2, 0), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(3), Blocks.CARVED_PUMPKIN.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildFarmLamp(ServerWorld world, BlockPos origin) {
		world.setBlockState(origin, Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(2), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void clearFarmColumn(ServerWorld world, BlockPos pos, int height) {
		for (int y = 0; y <= height; y++) {
			BlockPos cursor = pos.up(y);
			if (canReplaceFarmSurface(world, cursor)) {
				world.setBlockState(cursor, Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
	}

	private static void reinforceTowers(ServerWorld world, BlockPos center, int level) {
		for (BlockPos towerOffset : CityLayout.WATCHTOWERS) {
			BlockPos origin = center.add(towerOffset);
			int radius = 2 + level;
			int height = 9 + level * 3;
			MilitaryStructureKit.buildFortifiedWatchtower(world, origin, radius, height, level);
		}
	}

	private static void fillDown(ServerWorld world, BlockPos pos, Block block) {
		world.setBlockState(pos, block.getDefaultState(), SET_BLOCK_FLAGS);
		BlockPos cursor = pos.down();
		while (cursor.getY() > world.getBottomY() && canReplaceFoundation(world, cursor)) {
			world.setBlockState(cursor, block.getDefaultState(), SET_BLOCK_FLAGS);
			cursor = cursor.down();
		}
	}

	private static boolean canReplaceFoundation(ServerWorld world, BlockPos pos) {
		BlockState state = world.getBlockState(pos);
		return state.isAir()
				|| !state.getFluidState().isEmpty()
				|| !state.isSideSolidFullSquare(world, pos, Direction.UP);
	}

	private static boolean canReplaceFarmSurface(ServerWorld world, BlockPos pos) {
		BlockState state = world.getBlockState(pos);
		return state.isAir()
				|| state.isOf(Blocks.WHEAT)
				|| state.isOf(Blocks.OAK_FENCE)
				|| state.isOf(Blocks.OAK_FENCE_GATE)
				|| state.isOf(Blocks.HAY_BLOCK)
				|| state.isOf(Blocks.OAK_LOG)
				|| state.isOf(Blocks.OAK_LEAVES)
				|| !state.isSideSolidFullSquare(world, pos, Direction.UP);
	}
}
