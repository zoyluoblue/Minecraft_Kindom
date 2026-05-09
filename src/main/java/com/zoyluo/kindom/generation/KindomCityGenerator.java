package com.zoyluo.kindom.generation;

import com.zoyluo.kindom.Kindom;
import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.data.CityLayout;
import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import com.zoyluo.kindom.entity.AbstractKingdomSoldierEntity;
import com.zoyluo.kindom.entity.CitizenEntity;
import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.SignBlock;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.block.entity.SignText;
import net.minecraft.block.enums.BedPart;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;

import java.util.Arrays;
import java.util.Optional;

public final class KindomCityGenerator {
	private static final int SET_BLOCK_FLAGS = Block.NOTIFY_ALL;
	private static final int TERRAIN_SAMPLE_STEP = 8;
	private static final int FORCED_CLEAR_HEIGHT = 36;

	private KindomCityGenerator() {
	}

	public static Optional<CityData> generateCapital(ServerWorld world, ServerPlayerEntity player, KingdomData kingdom) {
		if (!world.getRegistryKey().equals(World.OVERWORLD)) {
			player.sendMessage(net.minecraft.text.Text.literal("当前版本只能在主世界创建王国主城。"), false);
			return Optional.empty();
		}

		CityGenerationConfig config = CityGenerationConfig.VILLAGE;
		BlockPos cityCenter = selectCapitalCenter(world, player.getBlockPos(), config);

		if (overlapsExistingCity(world, cityCenter, config)) {
			player.sendMessage(net.minecraft.text.Text.literal("这里距离已有城池太近，无法生成主城。请离开已有城池范围后再试。"), false);
			return Optional.empty();
		}

		CityData city = new CityData(kingdom.name + "主城", kingdom.id, world.getRegistryKey().getValue().toString(), cityCenter.getX(), cityCenter.getY() + 1, cityCenter.getZ());
		city.capital = true;
		city.population = config.citizens() + 3;
		city.buildingCount = 9;
		city.wallLevel = 1;
		city.warehouseLevel = 1;
		city.barracksLevel = 1;
		city.farmLevel = 1;
		city.arrowTowerLevel = 1;
		city.barracksX = cityCenter.getX() + CityLayout.BARRACKS.getX();
		city.barracksY = cityCenter.getY() + CityLayout.BARRACKS.getY();
		city.barracksZ = cityCenter.getZ() + CityLayout.BARRACKS.getZ();

		flattenArea(world, cityCenter, config);
		buildOuterTerrainTransitions(world, cityCenter, config.wallRadius());
		buildGateRamp(world, cityCenter, config.wallRadius());
		buildContextualOuterFeatures(world, cityCenter, config.wallRadius());
		player.sendMessage(Text.literal("已强制开辟主城地形：清理山体、排水并填实悬空地基。"), false);
		buildRoads(world, cityCenter, config);
		buildWall(world, cityCenter, config);
		placeCoreAndBuildings(world, cityCenter);
		buildCityLandscaping(world, cityCenter);
		buildOtherCityBeautyLayer(world, cityCenter);
		MilitaryStructureKit.buildCorePavilion(world, cityCenter, 1);
		world.setBlockState(cityCenter.up(), Kindom.CITY_CORE.getDefaultState(), SET_BLOCK_FLAGS);
		placeBuildingSigns(world, cityCenter);
		spawnCitizens(world, cityCenter, city, kingdom, config);
		spawnWorkers(world, cityCenter, city, kingdom, Kindom.FARMER, 2, CityLayout.FARM.getX() - 6, CityLayout.FARM.getZ());
		spawnWorkers(world, cityCenter, city, kingdom, Kindom.ENGINEER, 1, CityLayout.WAREHOUSE.getX(), CityLayout.WAREHOUSE.getZ() + 5);
		spawnSoldiers(world, cityCenter, city, kingdom, Kindom.MILITIA, config.militia(), CityLayout.BARRACKS.getX() - 4, CityLayout.BARRACKS.getZ() + 5);
		spawnSoldiers(world, cityCenter, city, kingdom, Kindom.SWORDSMAN, config.swordsmen(), CityLayout.BARRACKS.getX() + 1, CityLayout.BARRACKS.getZ() + 5);

		return Optional.of(city);
	}

	private static BlockPos selectCapitalCenter(ServerWorld world, BlockPos playerPos, CityGenerationConfig config) {
		int groundY = chooseBuildGroundY(world, playerPos.getX(), playerPos.getZ(), config);
		return new BlockPos(playerPos.getX(), groundY, playerPos.getZ());
	}

	private static int chooseBuildGroundY(ServerWorld world, int centerX, int centerZ, CityGenerationConfig config) {
		int radius = config.wallRadius();
		int samplesPerSide = (radius * 2 + TERRAIN_SAMPLE_STEP - 1) / TERRAIN_SAMPLE_STEP;
		int[] heights = new int[samplesPerSide * samplesPerSide + 1];
		int index = 0;
		for (int x = -radius; x < radius; x += TERRAIN_SAMPLE_STEP) {
			for (int z = -radius; z < radius; z += TERRAIN_SAMPLE_STEP) {
				heights[index++] = surfaceY(world, centerX + x, centerZ + z);
			}
		}
		heights[index++] = surfaceY(world, centerX, centerZ);
		if (index < heights.length) {
			heights = Arrays.copyOf(heights, index);
		}
		Arrays.sort(heights);
		int percentileIndex = Math.min(heights.length - 1, Math.max(0, (int) Math.floor((heights.length - 1) * 0.55D)));
		int chosenY = heights[percentileIndex];
		int maxGroundY = world.getTopYInclusive() - Math.max(config.clearHeight(), FORCED_CLEAR_HEIGHT) - 4;
		int minGroundY = world.getBottomY() + 8;
		if (maxGroundY < minGroundY) {
			return chosenY;
		}
		return Math.max(minGroundY, Math.min(chosenY, maxGroundY));
	}

	private static int surfaceY(ServerWorld world, int x, int z) {
		return world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
	}

	private static boolean overlapsExistingCity(ServerWorld world, BlockPos center, CityGenerationConfig config) {
		String worldKey = world.getRegistryKey().getValue().toString();
		int radius = config.wallRadius();
		for (CityData city : KindomStore.get().cities) {
			if (!worldKey.equals(city.worldKey)) {
				continue;
			}
			long dx = center.getX() - city.x;
			long dz = center.getZ() - city.z;
			long minDistance = (long) radius + city.radius();
			if (dx * dx + dz * dz <= minDistance * minDistance) {
				return true;
			}
		}
		return false;
	}

	private static void flattenArea(ServerWorld world, BlockPos center, CityGenerationConfig config) {
		int radius = config.wallRadius();
		int clearHeight = Math.max(config.clearHeight(), FORCED_CLEAR_HEIGHT);
		int topLimit = world.getTopYInclusive();
		for (int x = -radius; x < radius; x++) {
			for (int z = -radius; z < radius; z++) {
				BlockPos ground = center.add(x, 0, z);
				int naturalTopY = surfaceY(world, ground.getX(), ground.getZ());
				int clearTopY = Math.min(topLimit, Math.max(center.getY() + clearHeight, naturalTopY + 2));
				for (int y = center.getY() + 1; y <= clearTopY; y++) {
					world.setBlockState(new BlockPos(ground.getX(), y, ground.getZ()), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
				}
				boolean retainingEdge = Math.abs(x) >= radius - 3 || Math.abs(z) >= radius - 3;
				world.setBlockState(ground, retainingEdge ? Blocks.STONE_BRICKS.getDefaultState() : Blocks.GRASS_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(ground.down(), retainingEdge ? Blocks.STONE_BRICKS.getDefaultState() : Blocks.DIRT.getDefaultState(), SET_BLOCK_FLAGS);
				fillFoundationDown(world, ground.down(2), retainingEdge ? Blocks.STONE_BRICKS.getDefaultState() : Blocks.STONE.getDefaultState());
			}
		}
	}

	private static void fillFoundationDown(ServerWorld world, BlockPos start, BlockState foundationState) {
		BlockPos cursor = start;
		while (cursor.getY() > world.getBottomY()) {
			BlockState state = world.getBlockState(cursor);
			if (!canReplaceForFoundation(world, cursor, state)) {
				return;
			}
			world.setBlockState(cursor, foundationState, SET_BLOCK_FLAGS);
			cursor = cursor.down();
		}
	}

	private static boolean canReplaceForFoundation(ServerWorld world, BlockPos pos, BlockState state) {
		return state.isAir()
				|| !state.getFluidState().isEmpty()
				|| !state.isSideSolidFullSquare(world, pos, Direction.UP);
	}

	private static void buildRoads(ServerWorld world, BlockPos center, CityGenerationConfig config) {
		buildRoads(world, center, config.wallRadius());
	}

	private static void buildRoads(ServerWorld world, BlockPos center, int wallRadius) {
		int radius = wallRadius - 2;
		for (int i = -radius; i <= radius; i++) {
			for (int width = -2; width <= 2; width++) {
				Block block = Math.abs(width) == 2 ? Blocks.POLISHED_ANDESITE : (Math.floorMod(i, 5) == 0 ? Blocks.SMOOTH_STONE : Blocks.STONE_BRICKS);
				world.setBlockState(center.add(width, 0, i), block.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(center.add(i, 0, width), block.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -7; x <= 7; x++) {
			for (int z = -7; z <= 7; z++) {
				int distance = Math.abs(x) + Math.abs(z);
				Block block = distance <= 5 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_SANDSTONE;
				world.setBlockState(center.add(x, 0, z), block.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int offset = -36; offset <= 36; offset += 12) {
			if (Math.abs(offset) <= 6) {
				continue;
			}
			buildLampPost(world, center.add(4, 1, offset));
			buildLampPost(world, center.add(-4, 1, offset));
			buildLampPost(world, center.add(offset, 1, 4));
			buildLampPost(world, center.add(offset, 1, -4));
		}
	}

	private static void buildCityLandscaping(ServerWorld world, BlockPos center) {
		buildCentralPlaza(world, center);
		buildPath(world, center, center.add(CityLayout.WAREHOUSE.getX(), 0, CityLayout.WAREHOUSE.getZ() + 5));
		buildPath(world, center, center.add(CityLayout.BARRACKS.getX(), 0, CityLayout.BARRACKS.getZ() + 5));
		buildPath(world, center, center.add(CityLayout.FARM.getX() - 6, 0, CityLayout.FARM.getZ()));
		buildPath(world, center, center.add(CityLayout.HOUSE_NORTH_WEST.getX(), 0, CityLayout.HOUSE_NORTH_WEST.getZ() + 5));
		buildPath(world, center, center.add(CityLayout.HOUSE_WEST.getX(), 0, CityLayout.HOUSE_WEST.getZ() + 5));
		buildResidentialYard(world, center.add(-24, 1, -30));
		buildWarehouseLoadingYard(world, center.add(CityLayout.WAREHOUSE.getX(), 1, CityLayout.WAREHOUSE.getZ() + 6));
		buildBarracksTrainingYard(world, center.add(CityLayout.BARRACKS.getX(), 1, CityLayout.BARRACKS.getZ() + 7));
		buildFarmApproach(world, center.add(CityLayout.FARM.getX() - 6, 1, CityLayout.FARM.getZ()));
		buildDistrictGreenery(world, center);
		buildMilitaryVisualLayer(world, center, CityLayout.INITIAL_RADIUS);
	}

	private static void buildPath(ServerWorld world, BlockPos start, BlockPos end) {
		int xStep = Integer.compare(end.getX(), start.getX());
		for (int x = start.getX(); x != end.getX(); x += xStep) {
			placePathTile(world, new BlockPos(x, start.getY(), start.getZ()));
		}
		int zStep = Integer.compare(end.getZ(), start.getZ());
		for (int z = start.getZ(); z != end.getZ(); z += zStep) {
			placePathTile(world, new BlockPos(end.getX(), start.getY(), z));
		}
		placePathTile(world, end);
	}

	private static void placePathTile(ServerWorld world, BlockPos pos) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				BlockPos tile = pos.add(dx, 0, dz);
				Block block = Math.abs(dx) + Math.abs(dz) == 0 ? Blocks.SMOOTH_STONE : Blocks.POLISHED_ANDESITE;
				world.setBlockState(tile, block.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
	}

	private static void buildCentralPlaza(ServerWorld world, BlockPos center) {
		for (int x = -8; x <= 8; x++) {
			for (int z = -8; z <= 8; z++) {
				if (Math.abs(x) <= 1 && Math.abs(z) <= 1) {
					continue;
				}
				if (Math.abs(x) == 8 || Math.abs(z) == 8) {
					world.setBlockState(center.add(x, 0, z), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
				} else if ((Math.abs(x) + Math.abs(z)) % 4 == 0) {
					world.setBlockState(center.add(x, 0, z), Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		buildLampPost(world, center.add(6, 1, 6));
		buildLampPost(world, center.add(-6, 1, 6));
		buildLampPost(world, center.add(6, 1, -6));
		buildLampPost(world, center.add(-6, 1, -6));
		world.setBlockState(center.add(4, 1, 0), Blocks.BELL.getDefaultState(), SET_BLOCK_FLAGS);
		for (int i = -3; i <= 3; i += 3) {
			world.setBlockState(center.add(i, 1, 7), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(i, 2, 7), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		}
		buildPlazaFountain(world, center.add(0, 1, -7));
		buildFlagPair(world, center.add(-7, 1, 0));
		buildFlagPair(world, center.add(7, 1, 0));
	}

	private static void buildResidentialYard(ServerWorld world, BlockPos origin) {
		for (int x = -7; x <= 7; x++) {
			for (int z = -5; z <= 5; z++) {
				boolean edge = Math.abs(x) == 7 || Math.abs(z) == 5;
				if (edge) {
					if (Math.abs(x) <= 4 && Math.abs(z) == 5) {
						continue;
					}
					world.setBlockState(origin.add(x, -1, z), Blocks.GRASS_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
					world.setBlockState(origin.add(x, 0, z), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		world.setBlockState(origin.add(0, -1, 0), Blocks.WATER.getDefaultState(), SET_BLOCK_FLAGS);
		for (Direction direction : Direction.Type.HORIZONTAL) {
			world.setBlockState(origin.add(direction.getOffsetX(), -1, direction.getOffsetZ()), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(4, 0, 0), Blocks.CAMPFIRE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-4, 0, 0), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildWarehouseLoadingYard(ServerWorld world, BlockPos origin) {
		for (int x = -4; x <= 4; x++) {
			for (int z = -1; z <= 3; z++) {
				world.setBlockState(origin.add(x, -1, z), Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -3; x <= 3; x += 3) {
			world.setBlockState(origin.add(x, 0, 2), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, 1, 2), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
		}
		buildLampPost(world, origin.add(5, 0, 1));
	}

	private static void buildBarracksTrainingYard(ServerWorld world, BlockPos origin) {
		for (int x = -6; x <= 6; x++) {
			for (int z = -2; z <= 4; z++) {
				boolean edge = Math.abs(x) == 6 || z == 4;
				world.setBlockState(origin.add(x, -1, z), edge ? Blocks.COARSE_DIRT.getDefaultState() : Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
				if (edge) {
					world.setBlockState(origin.add(x, 0, z), Blocks.SPRUCE_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int x = -4; x <= 4; x += 4) {
			world.setBlockState(origin.add(x, -1, 3), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, 0, 3), Blocks.TARGET.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, 0, 0), Blocks.GRINDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildFarmApproach(ServerWorld world, BlockPos origin) {
		for (int x = -2; x <= 2; x++) {
			for (int z = -4; z <= 4; z++) {
				world.setBlockState(origin.add(x, -1, z), Math.abs(x) == 2 ? Blocks.SMOOTH_SANDSTONE.getDefaultState() : Blocks.DIRT_PATH.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		buildLampPost(world, origin.add(-3, 0, 0));
		buildLampPost(world, origin.add(3, 0, 0));
	}

	private static void buildLampPost(ServerWorld world, BlockPos origin) {
		world.setBlockState(origin, Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(2), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(3), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildPlazaFountain(ServerWorld world, BlockPos origin) {
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				int distance = Math.abs(x) + Math.abs(z);
				if (distance == 3) {
					world.setBlockState(origin.add(x, -1, z), Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
				} else if (distance <= 2) {
					world.setBlockState(origin.add(x, -1, z), Blocks.WATER.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		world.setBlockState(origin.add(0, 0, 0), Blocks.QUARTZ_PILLAR.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 1, 0), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildFlagPair(ServerWorld world, BlockPos origin) {
		for (int y = 0; y <= 4; y++) {
			world.setBlockState(origin.up(y), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.up(5), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 3, 1), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
	}

	private static void buildDistrictGreenery(ServerWorld world, BlockPos center) {
		buildDecorativeTree(world, center.add(12, 1, 12));
		buildDecorativeTree(world, center.add(-12, 1, 12));
		buildDecorativeTree(world, center.add(12, 1, -12));
		buildDecorativeTree(world, center.add(-12, 1, -12));
		buildFlowerBed(world, center.add(CityLayout.HOUSE_NORTH_WEST.getX() + 8, 1, CityLayout.HOUSE_NORTH_WEST.getZ()));
		buildFlowerBed(world, center.add(CityLayout.WAREHOUSE.getX() + 11, 1, CityLayout.WAREHOUSE.getZ() - 8));
		buildFlowerBed(world, center.add(CityLayout.BARRACKS.getX() - 13, 1, CityLayout.BARRACKS.getZ()));
	}

	private static void buildMilitaryVisualLayer(ServerWorld world, BlockPos center, int radius) {
		int gateZ = radius - 9;
		MilitaryStructureKit.buildCheckpointBooth(world, center.add(-9, 1, gateZ), Direction.SOUTH);
		MilitaryStructureKit.buildCheckpointBooth(world, center.add(9, 1, gateZ), Direction.SOUTH);
		MilitaryStructureKit.buildSandbagLine(world, center.add(-18, 1, gateZ - 4), Direction.EAST, 12);
		MilitaryStructureKit.buildSandbagLine(world, center.add(7, 1, gateZ - 4), Direction.EAST, 12);
		MilitaryStructureKit.buildCommandTent(world, center.add(-15, 1, 36), Direction.SOUTH);

		BlockPos warehouse = center.add(CityLayout.WAREHOUSE);
		MilitaryStructureKit.buildFuelTank(world, warehouse.add(-15, 0, 0), 4);
		MilitaryStructureKit.buildVehicleDepot(world, warehouse.add(-12, 0, -13), Direction.SOUTH);

		BlockPos barracks = center.add(CityLayout.BARRACKS);
		MilitaryStructureKit.buildTrenchLine(world, barracks.add(-9, 0, 9), Direction.EAST, 18);
		MilitaryStructureKit.buildSandbagLine(world, barracks.add(-10, 1, 13), Direction.EAST, 20);

		MilitaryStructureKit.buildBunker(world, center.add(-18, 1, -42), Direction.SOUTH, 3, 2);
		MilitaryStructureKit.buildBunker(world, center.add(18, 1, -42), Direction.SOUTH, 3, 2);
		MilitaryStructureKit.buildBunker(world, center.add(-43, 1, -10), Direction.EAST, 3, 2);
		MilitaryStructureKit.buildBunker(world, center.add(43, 1, 10), Direction.WEST, 3, 2);
	}

	private static void buildOtherCityBeautyLayer(ServerWorld world, BlockPos center) {
		buildFarmBeautyLayer(world, center.add(CityLayout.FARM));
		buildResidentialBeautyLayer(world, center);
		buildRoadAndPlazaBeautyLayer(world, center);
		buildSouthGateExteriorBeautyLayer(world, center, CityLayout.INITIAL_RADIUS);
		buildPublicFacilityBeautyLayer(world, center);
	}

	private static void buildFarmBeautyLayer(ServerWorld world, BlockPos farm) {
		buildFarmFieldPatch(world, farm.add(-2, 0, -2), 4, 4, "主田一区");
		buildFarmFieldPatch(world, farm.add(10, 0, -1), 4, 4, "主田二区");
		buildFarmFieldPatch(world, farm.add(2, 0, 12), 5, 4, "南侧农田");
		buildIrrigationChannel(world, farm.add(6, 0, -7), 19);
		buildSmallBridge(world, farm.add(6, 0, 2));
		buildEnhancedWindmillInterior(world, farm.add(-9, 0, -10));
		buildLargeFarmBarn(world, farm.add(16, 0, 10));
		buildLoadingCart(world, farm.add(9, 0, 11));
		buildAnimalPen(world, farm.add(-11, 0, 14), 3, 3, "牛羊牧场", Blocks.HAY_BLOCK);
		buildAnimalPen(world, farm.add(-3, 0, 15), 3, 3, "猪圈", Blocks.HAY_BLOCK);
		buildAnimalPen(world, farm.add(-11, 0, 22), 3, 3, "鸡舍", Blocks.HAY_BLOCK);
		buildOrchardRows(world, farm.add(-24, 0, 8));
		buildHarvestShed(world, farm.add(-18, 0, 20));
		buildFarmRestShelter(world, farm.add(2, 0, 29));
		buildGrainSilo(world, farm.add(22, 0, 15));
		buildFarmDefensePost(world, farm.add(-7, 0, -12));
		placeSign(world, farm.add(-7, 0, 0), 4, "农庄", "粮食与牲畜");
	}

	private static void buildFarmFieldPatch(ServerWorld world, BlockPos origin, int halfX, int halfZ, String label) {
		for (int x = -halfX; x <= halfX; x++) {
			for (int z = -halfZ; z <= halfZ; z++) {
				BlockPos ground = origin.add(x, -1, z);
				boolean edge = Math.abs(x) == halfX || Math.abs(z) == halfZ;
				fillFoundationDown(world, ground, Blocks.DIRT.getDefaultState());
				if (edge) {
					world.setBlockState(ground, Blocks.GRASS_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
					if (Math.abs(x) + Math.abs(z) != 0) {
						world.setBlockState(ground.up(), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
					}
				} else if (x == 0 || z == 0) {
					world.setBlockState(ground, Blocks.DIRT_PATH.getDefaultState(), SET_BLOCK_FLAGS);
				} else {
					world.setBlockState(ground, Blocks.FARMLAND.getDefaultState(), SET_BLOCK_FLAGS);
					world.setBlockState(ground.up(), Blocks.WHEAT.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		placeSign(world, origin.add(0, 0, halfZ + 1), 0, label, "分块农田");
	}

	private static void buildIrrigationChannel(ServerWorld world, BlockPos origin, int length) {
		for (int i = 0; i < length; i++) {
			BlockPos pos = origin.add(0, -1, i);
			world.setBlockState(pos, Blocks.WATER.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(pos.add(-1, 0, 0), Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(pos.add(1, 0, 0), Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
			if (i % 5 == 0) {
				buildFarmLanternPost(world, pos.add(2, 1, 0));
			}
		}
	}

	private static void buildSmallBridge(ServerWorld world, BlockPos origin) {
		for (int x = -2; x <= 2; x++) {
			world.setBlockState(origin.add(x, -1, 0), Blocks.OAK_PLANKS.getDefaultState(), SET_BLOCK_FLAGS);
			if (Math.abs(x) == 2) {
				world.setBlockState(origin.add(x, 0, 0), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
	}

	private static void buildEnhancedWindmillInterior(ServerWorld world, BlockPos origin) {
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				world.setBlockState(origin.add(x, -1, z), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
				if (Math.abs(x) == 2 || Math.abs(z) == 2) {
					world.setBlockState(origin.add(x, 0, z), Blocks.OAK_PLANKS.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		world.setBlockState(origin.add(-1, 0, 0), Blocks.COMPOSTER.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 0), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 0, 1), Blocks.CRAFTING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 1, 0), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		placeSign(world, origin.add(0, 0, 3), 0, "磨坊", "谷物加工");
	}

	private static void buildLargeFarmBarn(ServerWorld world, BlockPos origin) {
		buildByzantineShell(world, origin, 5, 4, 5, Blocks.OAK_DOOR, true);
		for (int x = -4; x <= 4; x += 2) {
			world.setBlockState(origin.add(x, 0, -2), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, 3, -2), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int y = 1; y <= 4; y++) {
			world.setBlockState(origin.add(-4, y, 0), Blocks.LADDER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.EAST), SET_BLOCK_FLAGS);
		}
		for (int x = -2; x <= 2; x++) {
			world.setBlockState(origin.add(x, 0, 5), Blocks.OAK_PLANKS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		placeSign(world, origin.add(0, 0, 6), 0, "大谷仓", "粮食仓储");
	}

	private static void buildLoadingCart(ServerWorld world, BlockPos origin) {
		world.setBlockState(origin, Blocks.OAK_PLANKS.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 0), Blocks.OAK_PLANKS.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-1, 0, 0), Blocks.OAK_PLANKS.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 1), Blocks.BLACK_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-1, 0, 1), Blocks.BLACK_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildAnimalPen(ServerWorld world, BlockPos origin, int halfX, int halfZ, String label, Block feed) {
		for (int x = -halfX; x <= halfX; x++) {
			for (int z = -halfZ; z <= halfZ; z++) {
				BlockPos ground = origin.add(x, -1, z);
				boolean edge = Math.abs(x) == halfX || Math.abs(z) == halfZ;
				world.setBlockState(ground, Blocks.GRASS_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
				if (edge) {
					world.setBlockState(ground.up(), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		world.setBlockState(origin.add(0, 0, -halfZ), Blocks.OAK_FENCE_GATE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-1, 0, 0), Blocks.WATER_CAULDRON.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 0), feed.getDefaultState(), SET_BLOCK_FLAGS);
		placeSign(world, origin.add(0, 0, halfZ + 1), 0, label, "牧场分区");
	}

	private static void buildOrchardRows(ServerWorld world, BlockPos origin) {
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 4; col++) {
				buildDecorativeTree(world, origin.add(col * 4, 0, row * 4));
			}
		}
		placeSign(world, origin.add(6, 0, 13), 0, "果园", "采摘区");
	}

	private static void buildHarvestShed(ServerWorld world, BlockPos origin) {
		for (int x = -3; x <= 3; x++) {
			for (int z = -2; z <= 2; z++) {
				boolean edge = Math.abs(x) == 3 || Math.abs(z) == 2;
				world.setBlockState(origin.add(x, -1, z), Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
				if (edge) {
					world.setBlockState(origin.add(x, 0, z), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
				world.setBlockState(origin.add(x, 3, z), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		world.setBlockState(origin, Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 0), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
		placeSign(world, origin.add(0, 0, 3), 0, "采摘小棚", "果园工具");
	}

	private static void buildFarmRestShelter(ServerWorld world, BlockPos origin) {
		buildHarvestShed(world, origin);
		world.setBlockState(origin.add(-1, 0, 0), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 0), Blocks.CAMPFIRE.getDefaultState(), SET_BLOCK_FLAGS);
		placeSign(world, origin.add(0, 0, 3), 0, "农民休息棚", "休息补给");
	}

	private static void buildGrainSilo(ServerWorld world, BlockPos origin) {
		for (int y = 0; y <= 8; y++) {
			for (Direction direction : Direction.Type.HORIZONTAL) {
				world.setBlockState(origin.offset(direction).up(y), (y > 6 ? Blocks.SMOOTH_SANDSTONE : Blocks.HAY_BLOCK).getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		world.setBlockState(origin.up(9), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
		placeSign(world, origin.add(0, 0, 3), 0, "粮仓塔", "高等级粮储");
	}

	private static void buildFarmDefensePost(ServerWorld world, BlockPos origin) {
		MilitaryStructureKit.buildCheckpointBooth(world, origin, Direction.EAST);
		MilitaryStructureKit.buildSandbagLine(world, origin.add(-3, 1, 3), Direction.EAST, 7);
		placeSign(world, origin.add(0, 0, 4), 0, "农庄岗亭", "农区防御");
	}

	private static void buildResidentialBeautyLayer(ServerWorld world, BlockPos center) {
		buildResidentialHouse(world, center.add(-34, 1, -34), 3, 3, false, "北街一号");
		buildResidentialHouse(world, center.add(-24, 1, -34), 4, 3, true, "北街二号");
		buildResidentialHouse(world, center.add(-36, 1, -22), 3, 3, false, "西街一号");
		buildResidentialHouse(world, center.add(-22, 1, -22), 4, 4, true, "西街二号");
		buildResidentialHouse(world, center.add(-14, 1, -34), 3, 3, false, "工匠小屋");
		buildResidentialHouse(world, center.add(-30, 1, -14), 3, 4, true, "两层民居");
		buildResidentialStreet(world, center.add(-29, 1, -28));
		buildResidentialWell(world, center.add(-29, 1, -28));
		buildNoticeBoard(world, center.add(-29, 1, -20), "居民区", "王国住所");
		buildMarketStall(world, center.add(-19, 1, -20), Blocks.HAY_BLOCK, "居民小集市");
		buildGreenBuffer(world, center.add(-8, 1, -27), Direction.NORTH, 16);
	}

	private static void buildResidentialHouse(ServerWorld world, BlockPos origin, int halfX, int halfZ, boolean twoStory, String label) {
		buildByzantineShell(world, origin, halfX, halfZ, twoStory ? 5 : 3, Blocks.OAK_DOOR, false);
		world.setBlockState(origin, Blocks.RED_CARPET.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-1, 0, -1), Blocks.CRAFTING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, -1), Blocks.FURNACE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-1, 0, 1), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
		placeBed(world, origin.add(1, 0, 1), Direction.SOUTH);
		world.setBlockState(origin.add(0, 2, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		if (twoStory) {
			for (int y = 1; y <= 5; y++) {
				world.setBlockState(origin.add(-halfX + 1, y, -halfZ + 1), Blocks.LADDER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.EAST), SET_BLOCK_FLAGS);
			}
			world.setBlockState(origin.add(0, 4, 0), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(1, 4, 0), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(0, 5, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		}
		buildResidentialYardDetails(world, origin.add(0, 0, halfZ + 5), label);
		placeSign(world, origin.add(0, 0, halfZ + 4), 0, label, "民居门牌");
	}

	private static void buildResidentialYardDetails(ServerWorld world, BlockPos origin, String label) {
		for (int x = -4; x <= 4; x++) {
			for (int z = -2; z <= 2; z++) {
				BlockPos ground = origin.add(x, -1, z);
				boolean edge = Math.abs(x) == 4 || Math.abs(z) == 2;
				world.setBlockState(ground, edge ? Blocks.SMOOTH_SANDSTONE.getDefaultState() : Blocks.GRASS_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
				if (!edge && Math.floorMod(x + z, 3) == 0) {
					world.setBlockState(ground.up(), Blocks.POPPY.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		world.setBlockState(origin.add(-3, 0, 0), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(3, 0, 0), Blocks.WATER_CAULDRON.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 0, 1), Blocks.WHITE_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildResidentialStreet(ServerWorld world, BlockPos origin) {
		for (int x = -18; x <= 18; x++) {
			world.setBlockState(origin.add(x, -1, 0), Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, -1, 1), Blocks.POLISHED_ANDESITE.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int z = -14; z <= 14; z++) {
			world.setBlockState(origin.add(0, -1, z), Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(1, -1, z), Blocks.POLISHED_ANDESITE.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int i = -12; i <= 12; i += 8) {
			buildLampPost(world, origin.add(i, 0, 3));
			buildLampPost(world, origin.add(3, 0, i));
		}
	}

	private static void buildResidentialWell(ServerWorld world, BlockPos origin) {
		for (Direction direction : Direction.Type.HORIZONTAL) {
			world.setBlockState(origin.offset(direction).down(), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.down(), Blocks.WATER.getDefaultState(), SET_BLOCK_FLAGS);
		for (int y = 0; y <= 3; y++) {
			world.setBlockState(origin.add(-1, y, -1), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(1, y, -1), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int x = -1; x <= 1; x++) {
			world.setBlockState(origin.add(x, 4, -1), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
		}
		placeSign(world, origin.add(0, 0, 2), 0, "公共水井", "居民取水");
	}

	private static void buildGreenBuffer(ServerWorld world, BlockPos origin, Direction direction, int length) {
		Direction side = direction.rotateYClockwise();
		for (int i = 0; i < length; i++) {
			BlockPos pos = origin.offset(direction, i);
			world.setBlockState(pos.down(), Blocks.GRASS_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			if (i % 4 == 0) {
				buildDecorativeTree(world, pos);
			} else {
				world.setBlockState(pos, i % 2 == 0 ? Blocks.POPPY.getDefaultState() : Blocks.BLUE_ORCHID.getDefaultState(), SET_BLOCK_FLAGS);
			}
			world.setBlockState(pos.offset(side).down(), Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildRoadAndPlazaBeautyLayer(ServerWorld world, BlockPos center) {
		for (int r = 18; r <= 22; r++) {
			for (int x = -r; x <= r; x++) {
				for (int z : new int[] {-r, r}) {
					if (Math.abs(x) <= 2 || Math.abs(z) <= 2) {
						continue;
					}
					world.setBlockState(center.add(x, 0, z), (Math.floorMod(Math.abs(x), 4) == 0 ? Blocks.SMOOTH_STONE : Blocks.POLISHED_ANDESITE).getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
			for (int z = -r; z <= r; z++) {
				for (int x : new int[] {-r, r}) {
					if (Math.abs(x) <= 2 || Math.abs(z) <= 2) {
						continue;
					}
					world.setBlockState(center.add(x, 0, z), (Math.floorMod(Math.abs(z), 4) == 0 ? Blocks.SMOOTH_STONE : Blocks.POLISHED_ANDESITE).getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int i = -46; i <= 46; i++) {
			for (int w = -2; w <= 2; w++) {
				Block block = w == 0 ? Blocks.SMOOTH_STONE : w == 2 || w == -2 ? Blocks.STONE_BRICKS : Blocks.POLISHED_ANDESITE;
				world.setBlockState(center.add(w, 0, i), block.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(center.add(i, 0, w), block.getDefaultState(), SET_BLOCK_FLAGS);
			}
			if (Math.floorMod(i, 10) == 0 && Math.abs(i) > 20) {
				world.setBlockState(center.add(3, 0, i), Blocks.WATER.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(center.add(i, 0, 3), Blocks.WATER.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (BlockPos pos : new BlockPos[] {
				center.add(-18, 1, -18), center.add(18, 1, -18), center.add(-18, 1, 18), center.add(18, 1, 18)
		}) {
			buildFlagPair(world, pos);
			buildFlowerBed(world, pos.add(0, 0, 3));
		}
		buildPlazaFountain(world, center.add(0, 1, -22));
		buildMonument(world, center.add(0, 1, 22), "王国纪念碑", "主城广场");
		buildBench(world, center.add(-6, 1, -22), Direction.EAST);
		buildBench(world, center.add(6, 1, -22), Direction.WEST);
		buildDistrictSign(world, center.add(-22, 1, 0), "西区", "仓库与民居");
		buildDistrictSign(world, center.add(22, 1, 0), "东区", "兵营与农庄");
		buildDistrictSign(world, center.add(0, 1, -22), "北区", "民居与内政");
		buildDistrictSign(world, center.add(0, 1, 22), "南区", "城门与市场");
	}

	private static void buildSouthGateExteriorBeautyLayer(ServerWorld world, BlockPos center, int radius) {
		int gateZ = radius - 8;
		MilitaryStructureKit.buildCheckpointBooth(world, center.add(-15, 1, gateZ), Direction.SOUTH);
		MilitaryStructureKit.buildCheckpointBooth(world, center.add(15, 1, gateZ), Direction.SOUTH);
		placeSign(world, center.add(-15, 1, gateZ + 4), 0, "左侧岗亭", "南门检查");
		placeSign(world, center.add(15, 1, gateZ + 4), 0, "右侧岗亭", "南门检查");
		buildCzechHedgehog(world, center.add(-4, 1, gateZ + 5));
		buildCzechHedgehog(world, center.add(4, 1, gateZ + 5));
		MilitaryStructureKit.buildSandbagLine(world, center.add(-22, 1, gateZ + 2), Direction.EAST, 10);
		MilitaryStructureKit.buildSandbagLine(world, center.add(13, 1, gateZ + 2), Direction.EAST, 10);
		buildRoadWarningLamp(world, center.add(-6, 1, gateZ + 6));
		buildRoadWarningLamp(world, center.add(6, 1, gateZ + 6));
		MilitaryStructureKit.buildCommandTent(world, center.add(-28, 1, gateZ - 6), Direction.SOUTH);
		placeSign(world, center.add(-28, 1, gateZ - 2), 0, "前线指挥帐", "战场调度");
		buildMedicalTent(world, center.add(28, 1, gateZ - 6));
		buildSupplyShed(world, center.add(-28, 1, gateZ + 7), "南门补给棚");
		buildWeaponCrates(world, center.add(25, 1, gateZ + 6));
		buildStableOrDepot(world, center.add(0, 1, gateZ + 12));
		buildTrainingTargets(world, center.add(18, 1, gateZ - 10));
		MilitaryStructureKit.buildBunker(world, center.add(-35, 1, gateZ - 4), Direction.SOUTH, 4, 2);
		MilitaryStructureKit.buildBunker(world, center.add(35, 1, gateZ - 4), Direction.SOUTH, 4, 2);
		MilitaryStructureKit.buildRadarMast(world, center.add(31, 1, gateZ + 7), 10);
	}

	private static void buildPublicFacilityBeautyLayer(ServerWorld world, BlockPos center) {
		buildNoticeBoard(world, center.add(-18, 1, 24), "公告栏", "王国消息");
		buildNoticeBoard(world, center.add(-12, 1, 24), "任务发布栏", "王国任务");
		buildResidentialWell(world, center.add(18, 1, 24));
		buildMarketStall(world, center.add(-6, 1, 30), Blocks.HAY_BLOCK, "粮食摊位");
		buildMarketStall(world, center.add(0, 1, 30), Blocks.CRAFTING_TABLE, "工具摊位");
		buildMarketStall(world, center.add(6, 1, 30), Blocks.SMITHING_TABLE, "武器摊位");
		buildMarketStall(world, center.add(12, 1, 30), Blocks.BARREL, "杂货摊位");
		buildBlacksmithStall(world, center.add(18, 1, 30));
		buildStableOrDepot(world, center.add(-20, 1, 34));
		buildSupplyShed(world, center.add(20, 1, 36), "公共仓储棚");
		buildGreenBuffer(world, center.add(-22, 1, 20), Direction.EAST, 12);
		buildMonument(world, center.add(22, 1, -20), "王国雕像", "公共景观");
		buildBench(world, center.add(-20, 1, 20), Direction.SOUTH);
		buildNoticeBoard(world, center.add(20, 1, -14), "训练公告", "巡逻集合");
		buildHighLampTower(world, center.add(-22, 1, -18));
		buildDrainageDitch(world, center.add(-24, 1, 18), Direction.EAST, 48);
		buildSmallBridge(world, center.add(0, 1, 18));
		buildDistrictSign(world, center.add(-26, 1, 26), "公共市场", "交易与补给");
	}

	private static void buildNoticeBoard(ServerWorld world, BlockPos origin, String title, String subtitle) {
		for (int x = -2; x <= 2; x++) {
			world.setBlockState(origin.add(x, 0, 0), Blocks.OAK_PLANKS.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, 1, 0), Blocks.OAK_PLANKS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(-3, 0, 0), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(3, 0, 0), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		placeSign(world, origin.add(0, 0, 1), 0, title, subtitle);
	}

	private static void buildMarketStall(ServerWorld world, BlockPos origin, Block displayBlock, String label) {
		for (int x = -2; x <= 2; x++) {
			for (int z = -1; z <= 1; z++) {
				world.setBlockState(origin.add(x, -1, z), Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
				if (Math.abs(x) == 2) {
					world.setBlockState(origin.add(x, 0, z), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
				world.setBlockState(origin.add(x, 3, z), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		world.setBlockState(origin, displayBlock.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 0), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
		placeSign(world, origin.add(0, 0, 2), 0, label, "市场摊位");
	}

	private static void buildBlacksmithStall(ServerWorld world, BlockPos origin) {
		buildMarketStall(world, origin, Blocks.ANVIL, "铁匠摊");
		world.setBlockState(origin.add(-1, 0, 0), Blocks.SMITHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(2, 0, 0), Blocks.GRINDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildMonument(ServerWorld world, BlockPos origin, String title, String subtitle) {
		world.setBlockState(origin.down(), Blocks.CHISELED_STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin, Blocks.QUARTZ_PILLAR.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(), Blocks.QUARTZ_PILLAR.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(2), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		placeSign(world, origin.add(0, 0, 2), 0, title, subtitle);
	}

	private static void buildBench(ServerWorld world, BlockPos origin, Direction facing) {
		Direction side = facing.rotateYClockwise();
		for (int i = -1; i <= 1; i++) {
			world.setBlockState(origin.offset(side, i), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildDistrictSign(ServerWorld world, BlockPos origin, String title, String subtitle) {
		world.setBlockState(origin, Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		placeSign(world, origin.add(0, 0, 1), 0, title, subtitle);
	}

	private static void buildCzechHedgehog(ServerWorld world, BlockPos origin) {
		world.setBlockState(origin, Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 0), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-1, 0, 0), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 0, 1), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 0, -1), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildRoadWarningLamp(ServerWorld world, BlockPos origin) {
		world.setBlockState(origin, Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(), Blocks.REDSTONE_LAMP.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(2), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
	}

	private static void buildMedicalTent(ServerWorld world, BlockPos origin) {
		for (int x = -3; x <= 3; x++) {
			for (int z = -2; z <= 2; z++) {
				world.setBlockState(origin.add(x, -1, z), Blocks.WHITE_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
				if (Math.abs(x) == 3 || Math.abs(z) == 2) {
					world.setBlockState(origin.add(x, 0, z), Blocks.WHITE_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
				}
				if (Math.abs(x) <= 2) {
					world.setBlockState(origin.add(x, 3, z), Blocks.WHITE_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		placeBed(world, origin.add(-1, 0, 0), Direction.EAST);
		world.setBlockState(origin.add(1, 0, 0), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
		placeSign(world, origin.add(0, 0, 3), 0, "医疗帐篷", "伤员救治");
	}

	private static void buildSupplyShed(ServerWorld world, BlockPos origin, String title) {
		for (int x = -3; x <= 3; x++) {
			for (int z = -2; z <= 2; z++) {
				world.setBlockState(origin.add(x, -1, z), Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
				if (Math.abs(x) == 3 || Math.abs(z) == 2) {
					world.setBlockState(origin.add(x, 0, z), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
				world.setBlockState(origin.add(x, 3, z), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		world.setBlockState(origin, Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 0), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
		placeSign(world, origin.add(0, 0, 3), 0, title, "补给设施");
	}

	private static void buildWeaponCrates(ServerWorld world, BlockPos origin) {
		for (int x = -2; x <= 2; x += 2) {
			world.setBlockState(origin.add(x, 0, 0), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, 1, 0), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		placeSign(world, origin.add(0, 0, 2), 0, "武器箱区域", "前线军械");
	}

	private static void buildStableOrDepot(ServerWorld world, BlockPos origin) {
		for (int x = -4; x <= 4; x++) {
			for (int z = -3; z <= 3; z++) {
				boolean edge = Math.abs(x) == 4 || Math.abs(z) == 3;
				world.setBlockState(origin.add(x, -1, z), Blocks.COARSE_DIRT.getDefaultState(), SET_BLOCK_FLAGS);
				if (edge) {
					world.setBlockState(origin.add(x, 0, z), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		world.setBlockState(origin.add(-2, 0, 0), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(2, 0, 0), Blocks.WATER_CAULDRON.getDefaultState(), SET_BLOCK_FLAGS);
		placeSign(world, origin.add(0, 0, 4), 0, "马厩与载具区", "停放补给");
	}

	private static void buildTrainingTargets(ServerWorld world, BlockPos origin) {
		for (int x = -4; x <= 4; x += 4) {
			world.setBlockState(origin.add(x, -1, 0), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, 0, 0), Blocks.TARGET.getDefaultState(), SET_BLOCK_FLAGS);
		}
		placeSign(world, origin.add(0, 0, 2), 0, "训练靶位", "前线操练");
	}

	private static void buildHighLampTower(ServerWorld world, BlockPos origin) {
		for (int y = 0; y <= 7; y++) {
			world.setBlockState(origin.up(y), y < 3 ? Blocks.STONE_BRICK_WALL.getDefaultState() : Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (Direction direction : Direction.Type.HORIZONTAL) {
			world.setBlockState(origin.offset(direction).up(7), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		}
		placeSign(world, origin.add(0, 0, 2), 0, "高灯柱", "城市照明");
	}

	private static void buildDrainageDitch(ServerWorld world, BlockPos origin, Direction direction, int length) {
		for (int i = 0; i < length; i++) {
			BlockPos pos = origin.offset(direction, i);
			world.setBlockState(pos.down(), Blocks.WATER.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(pos.offset(direction.rotateYClockwise()).down(), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(pos.offset(direction.rotateYCounterclockwise()).down(), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildDecorativeTree(ServerWorld world, BlockPos origin) {
		world.setBlockState(origin.down(), Blocks.GRASS_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		for (int y = 0; y <= 3; y++) {
			world.setBlockState(origin.up(y), Blocks.OAK_LOG.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				for (int y = 3; y <= 5; y++) {
					if (Math.abs(x) + Math.abs(z) + Math.max(0, y - 4) <= 4) {
						world.setBlockState(origin.add(x, y, z), Blocks.OAK_LEAVES.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
	}

	private static void buildFlowerBed(ServerWorld world, BlockPos origin) {
		for (int x = -3; x <= 3; x++) {
			for (int z = -1; z <= 1; z++) {
				BlockPos ground = origin.add(x, -1, z);
				boolean edge = Math.abs(x) == 3 || Math.abs(z) == 1;
				world.setBlockState(ground, edge ? Blocks.SMOOTH_SANDSTONE.getDefaultState() : Blocks.GRASS_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
				if (!edge && Math.floorMod(x + z, 2) == 0) {
					world.setBlockState(ground.up(), Blocks.POPPY.getDefaultState(), SET_BLOCK_FLAGS);
				} else if (!edge) {
					world.setBlockState(ground.up(), Blocks.BLUE_ORCHID.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
	}

	private static void reinforcePlatformEdge(ServerWorld world, BlockPos center, int radius) {
		int max = radius - 1;
		for (int x = -radius; x <= max; x++) {
			for (int z = -radius; z <= max; z++) {
				if (Math.abs(x) < radius - 3 && Math.abs(z) < radius - 3) {
					continue;
				}
				BlockPos ground = center.add(x, 0, z);
				world.setBlockState(ground, Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(ground.down(), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
				fillFoundationDown(world, ground.down(2), Blocks.STONE_BRICKS.getDefaultState());
			}
		}
	}

	private static void buildOuterTerrainTransitions(ServerWorld world, BlockPos center, int radius) {
		int max = radius - 1;
		for (int distance = 1; distance <= 6; distance++) {
			for (int x = -radius; x <= max; x++) {
				if (Math.abs(x) <= 5) {
					placeTransitionColumn(world, center.add(x, -Math.min(3, distance / 2), max + distance), distance, true);
				} else {
					placeTransitionColumn(world, center.add(x, -Math.min(3, distance / 2), max + distance), distance, false);
				}
				placeTransitionColumn(world, center.add(x, -Math.min(3, distance / 2), -radius - distance), distance, false);
			}
			for (int z = -radius; z <= max; z++) {
				placeTransitionColumn(world, center.add(-radius - distance, -Math.min(3, distance / 2), z), distance, false);
				placeTransitionColumn(world, center.add(max + distance, -Math.min(3, distance / 2), z), distance, false);
			}
		}
	}

	private static void placeTransitionColumn(ServerWorld world, BlockPos top, int distance, boolean keepForGateRamp) {
		if (!keepForGateRamp) {
			clearAbove(world, top, Math.max(4, distance + 1));
		}
		Block block = distance <= 2 ? Blocks.STONE_BRICKS : distance <= 4 ? Blocks.COBBLESTONE : Blocks.COARSE_DIRT;
		world.setBlockState(top, block.getDefaultState(), SET_BLOCK_FLAGS);
		fillFoundationDown(world, top.down(), block.getDefaultState());
		if (distance == 1 && !keepForGateRamp) {
			world.setBlockState(top.up(), Blocks.COBBLESTONE_WALL.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildGateRamp(ServerWorld world, BlockPos center, int radius) {
		int max = radius - 1;
		for (int distance = 0; distance <= 18; distance++) {
			int yOffset = -Math.min(4, distance / 4);
			int z = max + distance;
			int width = distance < 10 ? 4 : 3;
			for (int x = -width; x <= width; x++) {
				BlockPos top = center.add(x, yOffset, z);
				clearAbove(world, top, 4);
				boolean edge = Math.abs(x) == width;
				Block block = edge ? Blocks.STONE_BRICKS : (distance % 4 == 0 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE);
				world.setBlockState(top, block.getDefaultState(), SET_BLOCK_FLAGS);
				fillFoundationDown(world, top.down(), edge ? Blocks.STONE_BRICKS.getDefaultState() : Blocks.STONE.getDefaultState());
				if (edge && distance % 4 == 0) {
					world.setBlockState(top.up(), Blocks.COBBLESTONE_WALL.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
	}

	private static void buildContextualOuterFeatures(ServerWorld world, BlockPos center, int radius) {
		buildCornerSupports(world, center, radius);
		buildGateBridgeOrDock(world, center, radius);
	}

	private static void buildCornerSupports(ServerWorld world, BlockPos center, int radius) {
		int max = radius - 1;
		int[][] corners = {{-radius, -radius}, {max, -radius}, {-radius, max}, {max, max}};
		for (int[] corner : corners) {
			for (int dx = -1; dx <= 1; dx++) {
				for (int dz = -1; dz <= 1; dz++) {
					BlockPos top = center.add(corner[0] + dx, 0, corner[1] + dz);
					world.setBlockState(top, Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
					fillFoundationDown(world, top.down(), Blocks.STONE_BRICKS.getDefaultState());
				}
			}
		}
	}

	private static void buildGateBridgeOrDock(ServerWorld world, BlockPos center, int radius) {
		int max = radius - 1;
		int waterSamples = 0;
		int lowestSurface = center.getY();
		for (int x = -5; x <= 5; x += 2) {
			for (int z = max + 12; z <= max + 26; z += 4) {
				int surface = surfaceY(world, center.getX() + x, center.getZ() + z);
				lowestSurface = Math.min(lowestSurface, surface);
				if (!world.getBlockState(new BlockPos(center.getX() + x, surface, center.getZ() + z)).getFluidState().isEmpty()) {
					waterSamples++;
				}
			}
		}
		if (waterSamples >= 4) {
			buildDock(world, center.add(0, -1, max + 20));
		} else if (center.getY() - lowestSurface > 8) {
			buildStoneBridge(world, center, max + 19);
		} else {
			for (int z = max + 19; z <= max + 25; z++) {
				for (int x = -3; x <= 3; x++) {
					BlockPos ground = center.add(x, -4, z);
					world.setBlockState(ground, Math.abs(x) == 3 ? Blocks.STONE_BRICKS.getDefaultState() : Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
					fillFoundationDown(world, ground.down(), Blocks.STONE.getDefaultState());
				}
			}
		}
	}

	private static void buildDock(ServerWorld world, BlockPos origin) {
		for (int x = -5; x <= 5; x++) {
			for (int z = -2; z <= 8; z++) {
				BlockPos plank = origin.add(x, 0, z);
				boolean edge = Math.abs(x) == 5 || z == 8;
				world.setBlockState(plank, edge ? Blocks.SPRUCE_LOG.getDefaultState() : Blocks.SPRUCE_PLANKS.getDefaultState(), SET_BLOCK_FLAGS);
				fillFoundationDown(world, plank.down(), Blocks.OAK_LOG.getDefaultState());
				if (edge && Math.floorMod(x + z, 3) == 0) {
					world.setBlockState(plank.up(), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		buildLampPost(world, origin.add(-4, 1, 1));
		buildLampPost(world, origin.add(4, 1, 1));
	}

	private static void buildStoneBridge(ServerWorld world, BlockPos center, int startZ) {
		for (int z = startZ; z <= startZ + 18; z++) {
			int archLift = Math.max(0, 5 - Math.abs((startZ + 9) - z));
			for (int x = -4; x <= 4; x++) {
				BlockPos deck = center.add(x, -4 + archLift / 3, z);
				Block block = Math.abs(x) == 4 ? Blocks.STONE_BRICKS : Blocks.SMOOTH_STONE;
				world.setBlockState(deck, block.getDefaultState(), SET_BLOCK_FLAGS);
				if (Math.abs(x) == 4) {
					world.setBlockState(deck.up(), Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
				}
				if (Math.abs(x) == 3 && z % 5 == 0) {
					fillFoundationDown(world, deck.down(), Blocks.STONE_BRICKS.getDefaultState());
				}
			}
		}
	}

	private static void clearAbove(ServerWorld world, BlockPos top, int height) {
		int topLimit = Math.min(world.getTopYInclusive(), Math.max(surfaceY(world, top.getX(), top.getZ()) + 2, top.getY() + height));
		for (int y = top.getY() + 1; y <= topLimit; y++) {
			world.setBlockState(new BlockPos(top.getX(), y, top.getZ()), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildWall(ServerWorld world, BlockPos center, CityGenerationConfig config) {
		int radius = config.wallRadius();
		int max = radius - 1;
		for (int x = -radius; x <= max; x++) {
			for (int z = -radius; z <= max; z++) {
				boolean edge = x == -radius || x == max || z == -radius || z == max;
				if (!edge || isGateOpening(x, z, radius)) {
					continue;
				}
				for (int y = 1; y <= config.wallHeight(); y++) {
					Block block = y == config.wallHeight() ? Blocks.STONE_BRICK_WALL : Blocks.STONE_BRICKS;
					world.setBlockState(center.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int x = -2; x <= 2; x++) {
			world.setBlockState(center.add(x, 0, radius - 1), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static boolean isGateOpening(int x, int z, int radius) {
		return z == radius - 1 && x >= -2 && x <= 2;
	}

	private static void placeCoreAndBuildings(ServerWorld world, BlockPos center) {
		world.setBlockState(center.up(), Kindom.CITY_CORE.getDefaultState(), SET_BLOCK_FLAGS);
		MilitaryStructureKit.buildCorePavilion(world, center, 1);
		world.setBlockState(center.up(), Kindom.CITY_CORE.getDefaultState(), SET_BLOCK_FLAGS);
		placeSign(world, center.add(4, 1, 3), 12, "主城核心", "王国中心");
		buildWarehouse(world, center.add(CityLayout.WAREHOUSE));
		buildBarracks(world, center.add(CityLayout.BARRACKS));
		for (BlockPos tower : CityLayout.WATCHTOWERS) {
			buildWatchtower(world, center.add(tower));
		}
		buildHouse(world, center.add(CityLayout.HOUSE_NORTH_WEST));
		buildHouse(world, center.add(CityLayout.HOUSE_WEST));
		buildFarm(world, center.add(CityLayout.FARM));
		placeBuildingSigns(world, center);
	}

	public static void placeBuildingSigns(ServerWorld world, CityData city) {
		placeBuildingSigns(world, new BlockPos(city.x, city.y - 1, city.z), city.warehouseLevel, city.barracksLevel, city.arrowTowerLevel);
	}

	public static void placeCustomSign(ServerWorld world, BlockPos pos, int rotation, String firstLine, String secondLine) {
		placeSign(world, pos, rotation, firstLine, secondLine);
	}

	public static void repairCityFoundation(ServerWorld world, CityData city) {
		BlockPos center = new BlockPos(city.x, city.y - 1, city.z);
		int radius = city.radius();
		reinforcePlatformEdge(world, center, radius);
		buildOuterTerrainTransitions(world, center, radius);
		buildGateRamp(world, center, radius);
		buildContextualOuterFeatures(world, center, radius);
	}

	public static void repairCityRoads(ServerWorld world, CityData city) {
		BlockPos center = new BlockPos(city.x, city.y - 1, city.z);
		buildRoads(world, center, city.radius());
		buildCityLandscaping(world, center);
	}

	public static void repairCityGateRamp(ServerWorld world, CityData city) {
		buildGateRamp(world, new BlockPos(city.x, city.y - 1, city.z), city.radius());
	}

	public static int auditCity(ServerWorld world, CityData city) {
		BlockPos center = new BlockPos(city.x, city.y - 1, city.z);
		int missing = 0;
		if (!world.getBlockState(center.up()).isOf(Kindom.CITY_CORE)) {
			missing++;
		}
		if (world.getBlockState(center.add(0, 0, 0)).isAir()) {
			missing++;
		}
		int radius = city.radius();
		int max = radius - 1;
		for (BlockPos check : new BlockPos[] {
				center.add(-radius, 1, 0),
				center.add(max, 1, 0),
				center.add(0, 1, -radius),
				center.add(0, 1, max),
				center.add(CityLayout.WAREHOUSE),
				center.add(CityLayout.BARRACKS),
				center.add(CityLayout.FARM).down(),
				center.add(CityLayout.WATCHTOWERS[0])
		}) {
			if (world.getBlockState(check).isAir()) {
				missing++;
			}
		}
		return missing;
	}

	private static void placeBuildingSigns(ServerWorld world, BlockPos center) {
		placeBuildingSigns(world, center, 1, 1, 1);
	}

	private static void placeBuildingSigns(ServerWorld world, BlockPos center, int warehouseLevel, int barracksLevel, int arrowTowerLevel) {
		BlockPos warehouse = center.add(CityLayout.WAREHOUSE);
		int warehouseHalfZ = warehouseLevel <= 1 ? 5 : 4 + warehouseLevel;
		placeSign(world, warehouse.add(0, 0, warehouseHalfZ + 7), 0, "军械仓库", "资源与补给");
		placeSign(world, warehouse.add(-12, 0, -8), 0, "后勤载具库", "运输与维修");
		placeSign(world, warehouse.add(-15, 0, 4), 0, "燃料储备罐", "后勤设施");

		BlockPos barracks = center.add(CityLayout.BARRACKS);
		int barracksHalfX = barracksLevel <= 1 ? 8 : 6 + barracksLevel * 2;
		int barracksHalfZ = barracksLevel <= 1 ? 5 : 4 + barracksLevel;
		placeSign(world, barracks.add(-barracksHalfX - 2, 0, barracksHalfZ + 2), 4, "城防兵营", "锻造台在左翼");
		placeSign(world, barracks.add(barracksHalfX + 2, 0, barracksHalfZ + 7), 12, "训练靶场", "集合与操练");

		placeSign(world, center.add(CityLayout.FARM).add(-7, 0, 0), 4, "农庄", "粮食产出");
		placeSign(world, center.add(CityLayout.HOUSE_NORTH_WEST).add(0, 0, 5), 0, "民居", "国民住所");
		placeSign(world, center.add(CityLayout.HOUSE_WEST).add(0, 0, 5), 0, "民居", "国民住所");
		placeSign(world, center.add(0, 1, 15), 0, "主城议政厅", "核心控制台");
		placeSign(world, center.add(-15, 1, 40), 0, "战术指挥帐", "城防调度");
		placeSign(world, center.add(-9, 1, 44), 0, "南门岗亭", "入口警戒");
		placeSign(world, center.add(9, 1, 44), 0, "南门岗亭", "入口警戒");
		placeSign(world, center.add(-18, 1, -37), 0, "城防碉堡", "北墙火力点");
		placeSign(world, center.add(18, 1, -37), 0, "城防碉堡", "北墙火力点");
		placeSign(world, center.add(-38, 1, -10), 4, "城防碉堡", "西墙火力点");
		placeSign(world, center.add(38, 1, 10), 12, "城防碉堡", "东墙火力点");
		for (BlockPos tower : CityLayout.WATCHTOWERS) {
			placeSign(world, center.add(tower).add(0, 0, 7), tower.getZ() > 0 ? 0 : 8, "城防箭塔", "自动防御");
		}
	}

	private static void placeSign(ServerWorld world, BlockPos pos, int rotation, String firstLine, String secondLine) {
		BlockPos support = pos.down();
		BlockState supportState = world.getBlockState(support);
		if (supportState.isAir() || !supportState.getFluidState().isEmpty() || !supportState.isSideSolidFullSquare(world, support, Direction.UP)) {
			world.setBlockState(support, Blocks.POLISHED_ANDESITE.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(pos, Blocks.OAK_SIGN.getDefaultState().with(SignBlock.ROTATION, rotation), SET_BLOCK_FLAGS);
		if (world.getBlockEntity(pos) instanceof SignBlockEntity sign) {
			SignText text = new SignText()
					.withMessage(0, Text.literal(firstLine))
					.withMessage(1, Text.literal(secondLine));
			sign.setText(text, true);
			sign.setWaxed(true);
			sign.markDirty();
			world.updateListeners(pos, world.getBlockState(pos), world.getBlockState(pos), SET_BLOCK_FLAGS);
		}
	}

	private static void buildWarehouse(ServerWorld world, BlockPos origin) {
		MilitaryStructureKit.buildLogisticsDepot(world, origin, 7, 5, 5, 1);
		for (int z = -2; z <= 2; z++) {
			world.setBlockState(origin.add(-5, 0, z), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(-5, 1, z), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(5, 0, z), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(5, 1, z), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, 0, -3), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 1, -3), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 2, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-2, 0, 2), Blocks.CRAFTING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(2, 0, 2), Blocks.BLAST_FURNACE.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildBarracks(ServerWorld world, BlockPos origin) {
		MilitaryStructureKit.buildBarracksBlock(world, origin, 8, 5, 5, 1);
		world.setBlockState(origin.add(-6, 0, 1), Blocks.SMITHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-4, 0, 1), Blocks.GRINDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(4, 0, 1), Blocks.FLETCHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(6, 0, 1), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 2, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		buildWeaponRack(world, origin.add(-7, 0, 7));
		buildWeaponRack(world, origin.add(7, 0, 7));
	}

	private static void buildWatchtower(ServerWorld world, BlockPos origin) {
		MilitaryStructureKit.buildFortifiedWatchtower(world, origin, 4, 11, 1);
	}

	private static void placeBed(ServerWorld world, BlockPos foot, Direction facing) {
		world.setBlockState(foot, Blocks.RED_BED.getDefaultState()
				.with(HorizontalFacingBlock.FACING, facing)
				.with(BedBlock.PART, BedPart.FOOT), SET_BLOCK_FLAGS);
		world.setBlockState(foot.offset(facing), Blocks.RED_BED.getDefaultState()
				.with(HorizontalFacingBlock.FACING, facing)
				.with(BedBlock.PART, BedPart.HEAD), SET_BLOCK_FLAGS);
	}

	private static void buildHouse(ServerWorld world, BlockPos origin) {
		buildByzantineShell(world, origin, 3, 3, 3, Blocks.OAK_DOOR, false);
		world.setBlockState(origin.add(0, 0, 0), Blocks.RED_CARPET.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, -1), Blocks.CRAFTING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		placeBed(world, origin.add(-1, 0, -1), Direction.SOUTH);
		world.setBlockState(origin.add(0, 2, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-2, 0, 4), Blocks.POPPY.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(2, 0, 4), Blocks.BLUE_ORCHID.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 0, 5), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildFarm(ServerWorld world, BlockPos origin) {
		for (int x = -6; x <= 6; x++) {
			for (int z = -6; z <= 6; z++) {
				BlockPos pos = origin.add(x, -1, z);
				boolean fence = Math.abs(x) == 6 || Math.abs(z) == 6;
				fillFoundationDown(world, pos, Blocks.DIRT.getDefaultState());
				if (fence) {
					world.setBlockState(pos, Blocks.GRASS_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
					world.setBlockState(pos.up(), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				} else if (x == 0 || z == 0) {
					world.setBlockState(pos, Blocks.WATER.getDefaultState(), SET_BLOCK_FLAGS);
				} else {
					world.setBlockState(pos, Blocks.FARMLAND.getDefaultState(), SET_BLOCK_FLAGS);
					world.setBlockState(pos.up(), Blocks.WHEAT.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		world.setBlockState(origin.add(-6, 0, 0), Blocks.OAK_FENCE_GATE.getDefaultState(), SET_BLOCK_FLAGS);
		buildScarecrow(world, origin.add(-3, 0, -3));
		buildFarmLanternPost(world, origin.add(6, 0, -6));
		buildFarmLanternPost(world, origin.add(-6, 0, 6));
		buildBarn(world, origin.add(15, 0, 10));
		buildWindmill(world, origin.add(-9, 0, -10));
	}

	private static void buildBarn(ServerWorld world, BlockPos origin) {
		buildByzantineShell(world, origin, 3, 3, 3, Blocks.OAK_DOOR, false);
		world.setBlockState(origin.add(-1, 0, 0), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 0), Blocks.COMPOSTER.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 0, -1), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 4, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildWindmill(ServerWorld world, BlockPos origin) {
		for (int x = -1; x <= 1; x++) {
			for (int z = -1; z <= 1; z++) {
				fillFoundationDown(world, origin.add(x, -1, z), Blocks.STONE_BRICKS.getDefaultState());
				world.setBlockState(origin.add(x, -1, z), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int y = 0; y <= 7; y++) {
			world.setBlockState(origin.add(0, y, 0), y < 3 ? Blocks.QUARTZ_PILLAR.getDefaultState() : Blocks.OAK_LOG.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, 8, 0), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				if (Math.abs(x) == 2 || Math.abs(z) == 2) {
					world.setBlockState(origin.add(x, 2, z), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int i = 1; i <= 4; i++) {
			world.setBlockState(origin.add(i, 6, 0), Blocks.WHITE_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(-i, 6, 0), Blocks.WHITE_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(0, 6 + i, 0), Blocks.WHITE_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(0, 6 - i, 0), Blocks.WHITE_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildWeaponRack(ServerWorld world, BlockPos origin) {
		world.setBlockState(origin, Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(2), Blocks.RED_BANNER.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildScarecrow(ServerWorld world, BlockPos origin) {
		world.setBlockState(origin, Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(2), Blocks.HAY_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-1, 2, 0), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 2, 0), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(3), Blocks.CARVED_PUMPKIN.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildFarmLanternPost(ServerWorld world, BlockPos origin) {
		world.setBlockState(origin, Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(2), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildByzantineShell(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight, Block door, boolean storage) {
		for (int x = -halfX; x <= halfX; x++) {
			for (int z = -halfZ; z <= halfZ; z++) {
				fillFoundationDown(world, origin.add(x, -1, z), Blocks.STONE_BRICKS.getDefaultState());
				world.setBlockState(origin.add(x, -1, z), Blocks.POLISHED_ANDESITE.getDefaultState(), SET_BLOCK_FLAGS);
				for (int y = 0; y <= wallHeight + 4; y++) {
					boolean edge = Math.abs(x) == halfX || Math.abs(z) == halfZ;
					boolean corner = Math.abs(x) == halfX && Math.abs(z) == halfZ;
					boolean pillar = corner || (edge && Math.floorMod(Math.abs(x) + Math.abs(z), 4) == 0);
					boolean doorway = z == halfZ && Math.abs(x) <= 1 && y <= 2;
					boolean window = edge && !doorway && y >= 2 && y <= wallHeight - 1 && Math.floorMod(Math.abs(x) + Math.abs(z), 3) == 0;
					if (y <= wallHeight && pillar) {
						world.setBlockState(origin.add(x, y, z), Blocks.QUARTZ_PILLAR.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (y <= wallHeight && edge && !doorway && !window) {
						world.setBlockState(origin.add(x, y, z), (y == 0 ? Blocks.STONE_BRICKS : Blocks.SMOOTH_SANDSTONE).getDefaultState(), SET_BLOCK_FLAGS);
					} else if (y <= wallHeight && window) {
						world.setBlockState(origin.add(x, y, z), Blocks.GLASS_PANE.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (y == wallHeight + 1 && Math.abs(x) <= halfX + 1 && Math.abs(z) <= halfZ + 1) {
						world.setBlockState(origin.add(x, y, z), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (y == wallHeight + 2 && Math.abs(x) <= halfX - 1 && Math.abs(z) <= halfZ - 1) {
						world.setBlockState(origin.add(x, y, z), storage ? Blocks.SMOOTH_SANDSTONE.getDefaultState() : Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (y == wallHeight + 3 && Math.abs(x) <= 2 && Math.abs(z) <= 2) {
						world.setBlockState(origin.add(x, y, z), Blocks.QUARTZ_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (y == wallHeight + 4 && Math.abs(x) <= 1 && Math.abs(z) <= 1) {
						world.setBlockState(origin.add(x, y, z), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
					} else {
						world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		placeDoor(world, origin.add(0, 0, halfZ), door, Direction.SOUTH);
		decorateByzantineEntrance(world, origin, halfZ, wallHeight, storage);
		decorateByzantineRoof(world, origin, halfX, halfZ, wallHeight, storage);
	}

	private static void decorateByzantineEntrance(ServerWorld world, BlockPos origin, int halfZ, int wallHeight, boolean storage) {
		for (int x = -2; x <= 2; x++) {
			for (int z = halfZ + 1; z <= halfZ + 3; z++) {
				BlockPos ground = origin.add(x, -1, z);
				fillFoundationDown(world, ground, Blocks.STONE_BRICKS.getDefaultState());
				world.setBlockState(ground, Math.abs(x) == 2 ? Blocks.SMOOTH_SANDSTONE.getDefaultState() : Blocks.POLISHED_ANDESITE.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x : new int[] {-2, 2}) {
			for (int y = 0; y <= 2; y++) {
				world.setBlockState(origin.add(x, y, halfZ + 1), Blocks.QUARTZ_PILLAR.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -2; x <= 2; x++) {
			world.setBlockState(origin.add(x, 3, halfZ + 1), storage ? Blocks.SMOOTH_SANDSTONE.getDefaultState() : Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, 4, halfZ + 1), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-2, 2, halfZ + 2), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(2, 2, halfZ + 2), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-3, 1, halfZ + 1), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.WEST), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(3, 1, halfZ + 1), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.EAST), SET_BLOCK_FLAGS);
	}

	private static void decorateByzantineRoof(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight, boolean storage) {
		int y = wallHeight + 2;
		for (int x = -halfX; x <= halfX; x += 2) {
			world.setBlockState(origin.add(x, y, 0), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int z = -halfZ; z <= halfZ; z += 2) {
			world.setBlockState(origin.add(0, y, z), storage ? Blocks.SMOOTH_SANDSTONE.getDefaultState() : Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(-halfX, wallHeight + 1, -halfZ), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(halfX, wallHeight + 1, -halfZ), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void placeDoor(ServerWorld world, BlockPos lowerPos, Block door, Direction facing) {
		BlockState lower = door.getDefaultState()
				.with(HorizontalFacingBlock.FACING, facing)
				.with(DoorBlock.HALF, DoubleBlockHalf.LOWER);
		world.setBlockState(lowerPos, lower, SET_BLOCK_FLAGS);
		world.setBlockState(lowerPos.up(), lower.with(DoorBlock.HALF, DoubleBlockHalf.UPPER), SET_BLOCK_FLAGS);
	}

	private static void spawnCitizens(ServerWorld world, BlockPos center, CityData city, KingdomData kingdom, CityGenerationConfig config) {
		for (int i = 0; i < config.citizens(); i++) {
			CitizenEntity citizen = Kindom.CITIZEN.create(world, SpawnReason.COMMAND);
			if (citizen != null) {
				citizen.setOwnership(kingdom.id, city.id);
				int xOffset = -6 + (i % 3) * 2;
				int zOffset = -1 + (i / 3) * 2;
				citizen.refreshPositionAndAngles(center.getX() + xOffset + 0.5D, center.getY() + 1, center.getZ() + zOffset + 0.5D, 0.0F, 0.0F);
				world.spawnEntity(citizen);
			}
		}
	}

	private static void spawnSoldiers(ServerWorld world, BlockPos center, CityData city, KingdomData kingdom, EntityType<? extends AbstractKingdomSoldierEntity> entityType, int amount, int xOffset, int zOffset) {
		for (int i = 0; i < amount; i++) {
			AbstractKingdomSoldierEntity soldier = entityType.create(world, SpawnReason.COMMAND);
			if (soldier != null) {
				soldier.setOwnership(kingdom.id, city.id);
				soldier.refreshPositionAndAngles(center.getX() + xOffset + i + 0.5D, center.getY() + 1, center.getZ() + zOffset + 0.5D, 0.0F, 0.0F);
				world.spawnEntity(soldier);
			}
		}
	}

	private static void spawnWorkers(ServerWorld world, BlockPos center, CityData city, KingdomData kingdom, EntityType<? extends CitizenEntity> entityType, int amount, int xOffset, int zOffset) {
		for (int i = 0; i < amount; i++) {
			CitizenEntity worker = entityType.create(world, SpawnReason.COMMAND);
			if (worker != null) {
				worker.setOwnership(kingdom.id, city.id);
				worker.refreshPositionAndAngles(center.getX() + xOffset + i + 0.5D, center.getY() + 1, center.getZ() + zOffset + 0.5D, 0.0F, 0.0F);
				world.spawnEntity(worker);
				if (entityType.equals(Kindom.FARMER)) {
					city.farmers++;
				} else if (entityType.equals(Kindom.ENGINEER)) {
					city.engineers++;
				}
			}
		}
	}
}
