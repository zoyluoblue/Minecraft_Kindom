package com.zoyluo.kindom.generation;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.HorizontalFacingBlock;
import net.minecraft.block.LadderBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

public final class MilitaryStructureKit {
	private static final int SET_BLOCK_FLAGS = Block.NOTIFY_ALL;

	private MilitaryStructureKit() {
	}

	public static void buildSandbagLine(ServerWorld world, BlockPos origin, Direction direction, int length) {
		for (int i = 0; i < length; i++) {
			BlockPos base = origin.offset(direction, i);
			placeGround(world, base.down(), Blocks.COARSE_DIRT);
			world.setBlockState(base, Blocks.SMOOTH_SANDSTONE_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
			if (i % 3 == 1) {
				world.setBlockState(base.up(), Blocks.SANDSTONE_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
	}

	public static void buildTrenchLine(ServerWorld world, BlockPos origin, Direction direction, int length) {
		Direction side = direction.rotateYClockwise();
		for (int i = 0; i < length; i++) {
			BlockPos center = origin.offset(direction, i);
			placeGround(world, center.down(), Blocks.COARSE_DIRT);
			world.setBlockState(center, Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.down(), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
			for (Direction edgeDirection : new Direction[] {side, side.getOpposite()}) {
				BlockPos edge = center.offset(edgeDirection);
				placeGround(world, edge.down(), Blocks.COARSE_DIRT);
				world.setBlockState(edge, Blocks.SMOOTH_SANDSTONE_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
				if (i % 4 == 0) {
					world.setBlockState(edge.up(), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
			if (i % 6 == 3) {
				world.setBlockState(center.up(), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
	}

	public static void buildCheckpointBooth(ServerWorld world, BlockPos origin, Direction facing) {
		for (int x = -2; x <= 2; x++) {
			for (int z = -2; z <= 2; z++) {
				BlockPos ground = origin.add(x, -1, z);
				placeGround(world, ground, Blocks.STONE_BRICKS);
				boolean edge = Math.abs(x) == 2 || Math.abs(z) == 2;
				boolean doorway = z == 2 && Math.abs(x) <= 1;
				for (int y = 0; y <= 4; y++) {
					if (edge && !(doorway && y <= 2)) {
						Block block = y == 0 ? Blocks.STONE_BRICKS : y == 4 ? Blocks.GRAY_CONCRETE : Blocks.SMOOTH_STONE;
						world.setBlockState(origin.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (y > 0) {
						world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		for (int x = -3; x <= 3; x++) {
			world.setBlockState(origin.add(x, 4, 3), Blocks.GRAY_CONCRETE.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, 1, -1), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 3, 3), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, facing), SET_BLOCK_FLAGS);
	}

	public static void buildBunker(ServerWorld world, BlockPos origin, Direction entranceFacing, int halfX, int halfZ) {
		for (int x = -halfX; x <= halfX; x++) {
			for (int z = -halfZ; z <= halfZ; z++) {
				BlockPos ground = origin.add(x, -1, z);
				placeGround(world, ground, Blocks.STONE_BRICKS);
				boolean edge = Math.abs(x) == halfX || Math.abs(z) == halfZ;
				boolean entrance = isEntrance(x, z, halfX, halfZ, entranceFacing);
				for (int y = 0; y <= 3; y++) {
					if (edge && !(entrance && y <= 2)) {
						Block block = y == 0 ? Blocks.STONE_BRICKS : y == 3 ? Blocks.COBBLESTONE_SLAB : Blocks.SMOOTH_STONE;
						world.setBlockState(origin.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (y == 1 && edge) {
						world.setBlockState(origin.add(x, y, z), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (!edge && y > 0) {
						world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		world.setBlockState(origin.add(0, 1, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		int entranceDistance = entranceFacing.getAxis() == Direction.Axis.X ? halfX + 1 : halfZ + 1;
		buildSandbagLine(world, origin.offset(entranceFacing, entranceDistance).offset(entranceFacing.rotateYClockwise(), -2), entranceFacing.rotateYClockwise(), 5);
	}

	public static void buildFuelTank(ServerWorld world, BlockPos origin, int height) {
		for (int y = 0; y <= height; y++) {
			world.setBlockState(origin.up(y), Blocks.LIGHT_GRAY_CONCRETE.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(1, y, 0), Blocks.IRON_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(-1, y, 0), Blocks.IRON_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(0, y, 1), Blocks.IRON_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(0, y, -1), Blocks.IRON_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (Direction direction : Direction.Type.HORIZONTAL) {
			world.setBlockState(origin.offset(direction, 2), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.up(height + 1), Blocks.LIGHTNING_ROD.getDefaultState(), SET_BLOCK_FLAGS);
	}

	public static void buildVehicleDepot(ServerWorld world, BlockPos origin, Direction facing) {
		int halfX = 4;
		int halfZ = 3;
		for (int x = -halfX; x <= halfX; x++) {
			for (int z = -halfZ; z <= halfZ; z++) {
				BlockPos ground = origin.add(x, -1, z);
				placeGround(world, ground, Blocks.STONE_BRICKS);
				boolean edge = Math.abs(x) == halfX || Math.abs(z) == halfZ;
				boolean door = z == halfZ && Math.abs(x) <= 2;
				for (int y = 0; y <= 5; y++) {
					if (edge && !(door && y <= 3)) {
						Block block = y == 5 ? Blocks.GRAY_CONCRETE : y == 0 ? Blocks.STONE_BRICKS : Blocks.SMOOTH_STONE;
						world.setBlockState(origin.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (door && y <= 3) {
						world.setBlockState(origin.add(x, y, z), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (y > 0) {
						world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		world.setBlockState(origin.add(0, 4, halfZ), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, facing), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-2, 0, 0), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(2, 0, 0), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
	}

	public static void buildRadarMast(ServerWorld world, BlockPos origin, int height) {
		for (int y = 0; y <= height; y++) {
			world.setBlockState(origin.up(y), y < 3 ? Blocks.IRON_BLOCK.getDefaultState() : Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int i = 1; i <= 3; i++) {
			world.setBlockState(origin.add(i, height, 0), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(-i, height, 0), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(0, height, i), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(0, height, -i), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.up(height + 1), Blocks.LIGHTNING_ROD.getDefaultState(), SET_BLOCK_FLAGS);
	}

	public static void buildCommandTent(ServerWorld world, BlockPos origin, Direction facing) {
		for (int x = -3; x <= 3; x++) {
			for (int z = -2; z <= 2; z++) {
				placeGround(world, origin.add(x, -1, z), Blocks.COARSE_DIRT);
				if (Math.abs(x) == 3 || Math.abs(z) == 2) {
					world.setBlockState(origin.add(x, 0, z), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
				int roofHeight = 3 - Math.min(2, Math.abs(x));
				for (int y = 1; y <= roofHeight; y++) {
					world.setBlockState(origin.add(x, y, z), Blocks.GREEN_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		world.setBlockState(origin, Blocks.CARTOGRAPHY_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, 0), Blocks.LECTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 2, 3), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, facing), SET_BLOCK_FLAGS);
	}

	public static void buildLogisticsDepot(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight, int level) {
		clearVolume(world, origin, -halfX - 1, halfX + 1, -halfZ - 1, halfZ + 4, 0, wallHeight + 6);
		for (int x = -halfX; x <= halfX; x++) {
			for (int z = -halfZ; z <= halfZ; z++) {
				BlockPos ground = origin.add(x, -1, z);
				placeGround(world, ground, Blocks.STONE_BRICKS);
				world.setBlockState(ground, isOuterEdge(x, z, halfX, halfZ) ? Blocks.POLISHED_ANDESITE.getDefaultState() : Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
				for (int y = 0; y <= wallHeight; y++) {
					boolean edge = isOuterEdge(x, z, halfX, halfZ);
					boolean corner = Math.abs(x) == halfX && Math.abs(z) == halfZ;
					boolean rib = edge && Math.floorMod(Math.abs(x) + Math.abs(z), 5) == 0;
					boolean door = z == halfZ && Math.abs(x) <= 3 && y <= 4;
					boolean slit = edge && !door && y >= 2 && y <= wallHeight - 2 && Math.floorMod(Math.abs(x) + Math.abs(z) + y, 4) == 0;
					if ((corner || rib) && y <= wallHeight) {
						world.setBlockState(origin.add(x, y, z), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (edge && !door && !slit && y <= wallHeight) {
						Block block = y == 0 ? Blocks.STONE_BRICKS : y >= wallHeight - 1 ? Blocks.GRAY_CONCRETE : Blocks.LIGHT_GRAY_CONCRETE;
						world.setBlockState(origin.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (slit) {
						world.setBlockState(origin.add(x, y, z), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (!edge && y > 0) {
						world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		buildLogisticsGate(world, origin, halfX, halfZ, wallHeight);
		buildFlatMilitaryRoof(world, origin, halfX, halfZ, wallHeight, true);
		buildLogisticsLoadingFront(world, origin, halfX, halfZ, level);
		buildLogisticsInterior(world, origin, halfX, halfZ, wallHeight, level);
		buildLogisticsMezzanine(world, origin, halfX, halfZ, wallHeight, level);
		world.setBlockState(origin.add(0, wallHeight + 4, 0), Blocks.LIGHTNING_ROD.getDefaultState(), SET_BLOCK_FLAGS);
	}

	public static void buildBarracksBlock(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight, int level) {
		clearVolume(world, origin, -halfX - 2, halfX + 2, -halfZ - 2, halfZ + 8, 0, wallHeight + 7);
		for (int x = -halfX; x <= halfX; x++) {
			for (int z = -halfZ; z <= halfZ; z++) {
				BlockPos ground = origin.add(x, -1, z);
				placeGround(world, ground, Blocks.STONE_BRICKS);
				world.setBlockState(ground, isOuterEdge(x, z, halfX, halfZ) ? Blocks.POLISHED_ANDESITE.getDefaultState() : Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
				for (int y = 0; y <= wallHeight; y++) {
					boolean edge = isOuterEdge(x, z, halfX, halfZ);
					boolean corner = Math.abs(x) == halfX && Math.abs(z) == halfZ;
					boolean doorway = z == halfZ && Math.abs(x) <= 2 && y <= 4;
					boolean pillar = edge && Math.floorMod(Math.abs(x) + Math.abs(z), 4) == 0;
					boolean slit = edge && !doorway && y >= 2 && y <= wallHeight - 2 && Math.floorMod(Math.abs(x) + Math.abs(z) + y, 5) == 0;
					if ((corner || pillar) && y <= wallHeight) {
						world.setBlockState(origin.add(x, y, z), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (edge && !doorway && !slit && y <= wallHeight) {
						Block block = y == 0 ? Blocks.STONE_BRICKS : y >= wallHeight - 1 ? Blocks.GRAY_CONCRETE : Blocks.SMOOTH_STONE;
						world.setBlockState(origin.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (slit) {
						world.setBlockState(origin.add(x, y, z), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (!edge && y > 0) {
						world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		buildBarracksGate(world, origin, halfX, halfZ, wallHeight);
		buildBarracksGrandRoof(world, origin, halfX, halfZ, wallHeight, level);
		buildBarracksInterior(world, origin, halfX, halfZ, wallHeight, level);
		buildBarracksMezzanine(world, origin, halfX, halfZ, wallHeight, level);
		buildBarracksFrontParade(world, origin, halfX, halfZ, level);
		for (int x = -halfX + 3; x <= halfX - 3; x += 6) {
			world.setBlockState(origin.add(x, 2, halfZ + 1), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, wallHeight + 4, 0), Blocks.RED_BANNER.getDefaultState(), SET_BLOCK_FLAGS);
	}

	public static void buildFortifiedWatchtower(ServerWorld world, BlockPos origin, int radius, int height, int level) {
		clearVolume(world, origin, -radius - 2, radius + 2, -radius - 2, radius + 2, 0, height + 5);
		for (int x = -radius - 1; x <= radius + 1; x++) {
			for (int z = -radius - 1; z <= radius + 1; z++) {
				BlockPos ground = origin.add(x, -1, z);
				boolean plinthEdge = Math.abs(x) == radius + 1 || Math.abs(z) == radius + 1;
				placeGround(world, ground, plinthEdge ? Blocks.STONE_BRICKS : Blocks.POLISHED_ANDESITE);
			}
		}
		for (int x = -radius; x <= radius; x++) {
			for (int z = -radius; z <= radius; z++) {
				for (int y = 0; y <= height; y++) {
					boolean edge = isOuterEdge(x, z, radius, radius);
					boolean corner = Math.abs(x) == radius && Math.abs(z) == radius;
					boolean doorway = z == radius && Math.abs(x) <= 1 && y <= 2;
					boolean ladderShaft = x == 0 && z == -radius + 1;
					boolean floor = !ladderShaft && y > 0 && y % 4 == 0 && Math.abs(x) <= radius - 1 && Math.abs(z) <= radius - 1;
					boolean slit = edge && !doorway && y >= 3 && y <= height - 2 && y % 3 == 0;
					if (corner && !doorway) {
						world.setBlockState(origin.add(x, y, z), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (edge && !doorway && !slit) {
						Block block = y < 4 ? Blocks.STONE_BRICKS : y > height - 3 ? Blocks.GRAY_CONCRETE : Blocks.SMOOTH_STONE;
						world.setBlockState(origin.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (slit) {
						world.setBlockState(origin.add(x, y, z), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (floor) {
						world.setBlockState(origin.add(x, y, z), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
					} else {
						world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		for (int y = 0; y <= height + 1; y++) {
			world.setBlockState(origin.add(0, y, -radius), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(0, y, -radius + 1), Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
		}
		for (int x = -radius - 1; x <= radius + 1; x++) {
			for (int z = -radius - 1; z <= radius + 1; z++) {
				boolean platformEdge = Math.abs(x) == radius + 1 || Math.abs(z) == radius + 1;
				boolean parapet = Math.abs(x) == radius || Math.abs(z) == radius;
				if (platformEdge) {
					world.setBlockState(origin.add(x, height, z), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
					if (Math.floorMod(Math.abs(x) + Math.abs(z), 2) == 0) {
						world.setBlockState(origin.add(x, height + 1, z), Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
					}
				} else if (parapet && level >= 2) {
					world.setBlockState(origin.add(x, height + 1, z), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		buildWatchtowerInterior(world, origin, radius, height, level);
		buildWatchtowerRoof(world, origin, radius, height, level);
		buildWatchtowerCivicEnhancements(world, origin, radius, height, level);
		world.setBlockState(origin.add(0, height - 1, 0), Blocks.DISPENSER.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, height - 2, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, height - 3, radius + 1), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, height - 3, -radius - 1), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.NORTH), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(radius + 1, height - 3, 0), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.EAST), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-radius - 1, height - 3, 0), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.WEST), SET_BLOCK_FLAGS);
	}

	private static void buildLogisticsGate(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight) {
		for (int x = -4; x <= 4; x++) {
			for (int y = 0; y <= 5; y++) {
				boolean frame = Math.abs(x) == 4 || y >= 4;
				Block block = y >= 4 ? Blocks.GRAY_CONCRETE : Blocks.STONE_BRICKS;
				world.setBlockState(origin.add(x, y, halfZ + 1), frame ? block.getDefaultState() : Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -3; x <= 3; x++) {
			world.setBlockState(origin.add(x, 4, halfZ), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, 5, halfZ + 1), Blocks.GREEN_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(-5, 2, halfZ + 1), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.WEST), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(5, 2, halfZ + 1), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.EAST), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, Math.min(wallHeight + 2, 8), halfZ + 1), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildBarracksGate(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight) {
		for (int x = -4; x <= 4; x++) {
			for (int z = halfZ; z <= halfZ + 1; z++) {
				for (int y = 0; y <= 6; y++) {
					boolean sidePillar = Math.abs(x) == 4;
					boolean archShoulder = Math.abs(x) >= 3 && y >= 3;
					boolean crown = y >= 5;
					boolean openPassage = Math.abs(x) <= 2 && y <= 4;
					if (openPassage) {
						world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					} else if (sidePillar || archShoulder || crown) {
						Block block = crown ? Blocks.RED_TERRACOTTA : Blocks.STONE_BRICKS;
						world.setBlockState(origin.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
		}
		for (int x = -2; x <= 2; x++) {
			world.setBlockState(origin.add(x, 5, halfZ), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, 6, halfZ + 1), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int y = 1; y <= 4; y++) {
			world.setBlockState(origin.add(-3, y, halfZ + 2), Blocks.DARK_OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(3, y, halfZ + 2), Blocks.DARK_OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(-5, 2, halfZ + 1), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.WEST), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(5, 2, halfZ + 1), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.EAST), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, Math.min(wallHeight + 2, 9), halfZ + 1), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildLogisticsInterior(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight, int level) {
		for (int z = -halfZ + 1; z <= halfZ - 1; z++) {
			for (int x = -1; x <= 1; x++) {
				world.setBlockState(origin.add(x, 0, z), (Math.floorMod(z, 2) == 0 ? Blocks.YELLOW_CARPET : Blocks.GRAY_CARPET).getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int z = -halfZ + 2; z <= halfZ - 2; z += 2) {
			world.setBlockState(origin.add(-halfX + 2, 0, z), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(-halfX + 3, 0, z), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(halfX - 2, 0, z), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(halfX - 3, 0, z), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(-2, 0, -halfZ + 2), Blocks.SMITHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 0, -halfZ + 2), Blocks.ANVIL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(2, 0, -halfZ + 2), Blocks.BLAST_FURNACE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-2, 0, 1), Blocks.IRON_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(2, 0, 1), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		if (level >= 2) {
			world.setBlockState(origin.add(0, 0, 1), Blocks.CARTOGRAPHY_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(0, 1, 1), Blocks.LECTERN.getDefaultState(), SET_BLOCK_FLAGS);
		}
		placeChandelier(world, origin.add(0, Math.max(3, wallHeight - 1), 0));
		placeChandelier(world, origin.add(-Math.max(3, halfX - 4), Math.max(3, wallHeight - 1), 0));
		placeChandelier(world, origin.add(Math.max(3, halfX - 4), Math.max(3, wallHeight - 1), 0));
	}

	private static void buildBarracksInterior(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight, int level) {
		for (int z = -halfZ + 1; z <= halfZ - 1; z++) {
			for (int x = -1; x <= 1; x++) {
				world.setBlockState(origin.add(x, 0, z), Blocks.RED_CARPET.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int z = -halfZ + 2; z <= halfZ - 2; z += 3) {
			world.setBlockState(origin.add(-halfX + 3, 0, z), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(-halfX + 4, 0, z), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(halfX - 3, 0, z), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(halfX - 4, 0, z), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, 0, -halfZ + 2), Blocks.CARTOGRAPHY_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 0, -halfZ + 2), Blocks.LECTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-halfX + 2, 0, 1), Blocks.SMITHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-halfX + 4, 0, 1), Blocks.GRINDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(halfX - 2, 0, 1), Blocks.FLETCHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(halfX - 4, 0, 1), Blocks.ANVIL.getDefaultState(), SET_BLOCK_FLAGS);
		buildInteriorWeaponRack(world, origin.add(-halfX + 2, 0, -halfZ + 3));
		buildInteriorWeaponRack(world, origin.add(halfX - 2, 0, -halfZ + 3));
		if (level >= 2) {
			world.setBlockState(origin.add(-2, 0, 1), Blocks.IRON_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(2, 0, 1), Blocks.IRON_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		}
		placeChandelier(world, origin.add(0, Math.max(3, wallHeight - 1), 0));
		placeChandelier(world, origin.add(-Math.max(3, halfX - 5), Math.max(3, wallHeight - 1), 0));
		placeChandelier(world, origin.add(Math.max(3, halfX - 5), Math.max(3, wallHeight - 1), 0));
	}

	private static void buildWatchtowerInterior(ServerWorld world, BlockPos origin, int radius, int height, int level) {
		for (int y = 3; y < height - 1; y += 4) {
			world.setBlockState(origin.add(1, y, -radius + 2), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(-radius + 1, y - 2, 0), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(radius - 1, y - 2, 0), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
			if (level >= 2) {
				world.setBlockState(origin.add(0, y - 2, radius - 2), Blocks.FLETCHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		world.setBlockState(origin.add(0, height - 2, 0), Blocks.CARTOGRAPHY_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, height - 2, 0), Blocks.LECTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(-1, height - 2, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildWatchtowerCivicEnhancements(ServerWorld world, BlockPos origin, int radius, int height, int level) {
		world.setBlockState(origin.add(-1, 1, 0), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, 1, 0), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(0, 1, radius - 2), Blocks.CAMPFIRE.getDefaultState(), SET_BLOCK_FLAGS);
		int storageY = Math.max(3, height / 3);
		world.setBlockState(origin.add(-1, storageY, 0), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, storageY, 0), Blocks.FLETCHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		int firingY = Math.max(storageY + 3, height - 5);
		for (Direction direction : Direction.Type.HORIZONTAL) {
			BlockPos slit = origin.offset(direction, radius).up(firingY);
			world.setBlockState(slit, Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(slit.offset(direction.getOpposite()).up(), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (Direction direction : Direction.Type.HORIZONTAL) {
			for (int i = radius + 2; i <= radius + 6; i++) {
				BlockPos bridge = origin.offset(direction, i).up(height);
				world.setBlockState(bridge, Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
				if (i % 2 == 0) {
					world.setBlockState(bridge.offset(direction.rotateYClockwise()), Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
					world.setBlockState(bridge.offset(direction.rotateYCounterclockwise()), Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (Direction direction : Direction.Type.HORIZONTAL) {
			world.setBlockState(origin.offset(direction, radius + 3).up(1), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.offset(direction, radius + 4).up(1), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		if (level >= 2) {
			world.setBlockState(origin.add(0, height + 1, 0), Blocks.DISPENSER.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(0, height + 1, 1), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(0, height + 1, 2), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		}
		if (level >= 3) {
			world.setBlockState(origin.add(0, height + 4, 0), Blocks.LIGHTNING_ROD.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	public static void buildCorePavilion(ServerWorld world, BlockPos center, int level) {
		int half = 11 + Math.min(1, level / 3);
		int wallHeight = 7 + Math.min(2, level);
		int roofY = wallHeight + 1;
		BlockState coreState = world.getBlockState(center.up());
		clearVolume(world, center, -half - 4, half + 4, -half - 4, half + 6, 1, roofY + 10);
		buildCoreHallFoundation(world, center, half);
		buildCoreHallWalls(world, center, half, wallHeight);
		buildCoreHallExteriorDetails(world, center, half, wallHeight);
		buildCoreHallPortico(world, center, half, wallHeight);
		buildCoreHallGallery(world, center, half, wallHeight, level);
		buildCoreHallRoof(world, center, half, roofY, level);
		buildCoreHallInterior(world, center, half, wallHeight, level);
		buildCoreHallDoorSigns(world, center, half);
		for (Direction direction : Direction.Type.HORIZONTAL) {
			world.setBlockState(center.offset(direction, half + 1).up(4), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, direction), SET_BLOCK_FLAGS);
		}
		if (!coreState.isAir()) {
			world.setBlockState(center.up(), coreState, SET_BLOCK_FLAGS);
		}
	}

	private static void buildCoreHallFoundation(ServerWorld world, BlockPos center, int half) {
		for (int x = -half - 4; x <= half + 4; x++) {
			for (int z = -half - 4; z <= half + 5; z++) {
				boolean civicPlaza = Math.abs(x) <= half + 4 && Math.abs(z) <= half + 4;
				boolean mainPlatform = Math.abs(x) <= half + 1 && Math.abs(z) <= half + 1;
				boolean southStair = z > half + 1 && Math.abs(x) <= 7;
				boolean ring = civicPlaza && !mainPlatform;
				if (!mainPlatform && !southStair && !ring) {
					continue;
				}
				Block block = ring ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE;
				if (Math.abs(x) == half + 1 || Math.abs(z) == half + 1) {
					block = Blocks.STONE_BRICKS;
				}
				if (Math.abs(x) == half + 4 || Math.abs(z) == half + 4) {
					block = Blocks.SMOOTH_SANDSTONE;
				}
				if (Math.abs(x) <= 2 || Math.abs(z) <= 2) {
					block = Blocks.POLISHED_ANDESITE;
				}
				if (Math.abs(x) <= 1 && Math.abs(z) <= 1) {
					block = Blocks.CHISELED_STONE_BRICKS;
				}
				world.setBlockState(center.add(x, 0, z), block.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(center.add(x, -1, z), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -7; x <= 7; x++) {
			world.setBlockState(center.add(x, 0, half + 2), Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(x, 0, half + 3), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
			if (Math.abs(x) <= 5) {
				world.setBlockState(center.add(x, 0, half + 3), Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
			}
			if (Math.abs(x) <= 3) {
				world.setBlockState(center.add(x, 0, half + 4), Blocks.POLISHED_ANDESITE.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(center.add(x, 0, half + 5), Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
			}
		}
		for (Direction direction : Direction.Type.HORIZONTAL) {
			Direction side = direction.rotateYClockwise();
			for (int i = -4; i <= 4; i++) {
				BlockPos walkway = center.offset(direction, half + 4).offset(side, i);
				world.setBlockState(walkway, Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int i = -half + 2; i <= half - 2; i++) {
			if (Math.abs(i) % 5 == 0) {
				world.setBlockState(center.add(i, 0, 0), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(center.add(0, 0, i), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				int distance = Math.abs(x) + Math.abs(z);
				if (distance == 2 || distance == 3) {
					world.setBlockState(center.add(x, 0, z), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
				} else if (distance <= 1) {
					world.setBlockState(center.add(x, 0, z), Blocks.CHISELED_STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
	}

	private static void buildCoreHallWalls(ServerWorld world, BlockPos center, int half, int wallHeight) {
		for (int x = -half; x <= half; x++) {
			for (int z = -half; z <= half; z++) {
				boolean edge = Math.abs(x) == half || Math.abs(z) == half;
				if (!edge) {
					continue;
				}
				for (int y = 1; y <= wallHeight; y++) {
					if (isCoreHallDoorway(x, z, half, y)) {
						world.setBlockState(center.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
						continue;
					}
					if (isCoreHallWindow(x, z, half, y)) {
						Block glass = Math.floorMod(Math.abs(x) + Math.abs(z), 3) == 0 ? Blocks.RED_STAINED_GLASS : Blocks.YELLOW_STAINED_GLASS;
						world.setBlockState(center.add(x, y, z), glass.getDefaultState(), SET_BLOCK_FLAGS);
						continue;
					}
					boolean pillar = Math.floorMod(Math.abs(x) + Math.abs(z), 5) == 0 || Math.abs(x) == half && Math.abs(z) == half;
					Block block = pillar ? Blocks.STONE_BRICKS : y >= wallHeight - 1 ? Blocks.SMOOTH_SANDSTONE : Blocks.CALCITE;
					world.setBlockState(center.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int x : new int[] {-half, half}) {
			for (int z : new int[] {-half, half}) {
				for (int y = 1; y <= wallHeight + 3; y++) {
					Block block = y > wallHeight ? Blocks.SMOOTH_SANDSTONE : Blocks.STONE_BRICKS;
					world.setBlockState(center.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
				}
				world.setBlockState(center.add(x, wallHeight + 4, z), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
	}

	private static boolean isCoreHallDoorway(int x, int z, int half, int y) {
		if (y > 5) {
			return false;
		}
		boolean southDoor = z == half && Math.abs(x) <= 3;
		boolean northDoor = z == -half && Math.abs(x) <= 2;
		boolean sideDoor = Math.abs(x) == half && Math.abs(z) <= 2;
		return southDoor || northDoor || sideDoor;
	}

	private static boolean isCoreHallWindow(int x, int z, int half, int y) {
		if (y < 2 || y > 6) {
			return false;
		}
		boolean northSouth = Math.abs(z) == half && Math.abs(x) >= 5 && Math.floorMod(Math.abs(x), 4) <= 1;
		boolean eastWest = Math.abs(x) == half && Math.abs(z) >= 5 && Math.floorMod(Math.abs(z), 4) <= 1;
		return northSouth || eastWest;
	}

	private static void buildCoreHallExteriorDetails(ServerWorld world, BlockPos center, int half, int wallHeight) {
		for (Direction direction : Direction.Type.HORIZONTAL) {
			Direction side = direction.rotateYClockwise();
			for (int i = -half + 3; i <= half - 3; i += 4) {
				if (Math.abs(i) <= 3) {
					continue;
				}
				BlockPos base = center.offset(direction, half + 1).offset(side, i);
				for (int y = 1; y <= wallHeight + 1; y++) {
					Block block = y == wallHeight + 1 ? Blocks.SMOOTH_SANDSTONE : Blocks.STONE_BRICKS;
					world.setBlockState(base.up(y - 1), block.getDefaultState(), SET_BLOCK_FLAGS);
				}
				world.setBlockState(base.up(wallHeight + 2), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
			}
			for (int i = -half + 5; i <= half - 5; i += 4) {
				BlockPos window = center.offset(direction, half).offset(side, i);
				for (int y = 1; y <= 7; y++) {
					BlockPos leftFrame = window.offset(side.getOpposite()).up(y - 1);
					BlockPos rightFrame = window.offset(side).up(y - 1);
					if (y == 1 || y == 7) {
						for (int w = -1; w <= 1; w++) {
							world.setBlockState(window.offset(side, w).up(y - 1), Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
						}
					} else {
						world.setBlockState(leftFrame, Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
						world.setBlockState(rightFrame, Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
			}
			for (int i = -half + 4; i <= half - 4; i += 5) {
				world.setBlockState(center.offset(direction, half + 2).offset(side, i).up(3), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, direction), SET_BLOCK_FLAGS);
				world.setBlockState(center.offset(direction, half + 3).offset(side, i).up(1), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		buildCoreHallCornerTower(world, center, -half, -half, wallHeight);
		buildCoreHallCornerTower(world, center, half, -half, wallHeight);
		buildCoreHallCornerTower(world, center, -half, half, wallHeight);
		buildCoreHallCornerTower(world, center, half, half, wallHeight);
	}

	private static void buildCoreHallCornerTower(ServerWorld world, BlockPos center, int cornerX, int cornerZ, int wallHeight) {
		int sx = Integer.signum(cornerX);
		int sz = Integer.signum(cornerZ);
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				int x = cornerX + dx * sx;
				int z = cornerZ + dz * sz;
				boolean edge = Math.abs(dx) == 1 || Math.abs(dz) == 1;
				for (int y = 1; y <= wallHeight + 4; y++) {
					if (edge) {
						Block block = y > wallHeight + 1 ? Blocks.SMOOTH_SANDSTONE : Blocks.STONE_BRICKS;
						if (y >= 3 && y <= wallHeight && Math.floorMod(x + z + y, 4) == 0) {
							world.setBlockState(center.add(x, y, z), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
						} else {
							world.setBlockState(center.add(x, y, z), block.getDefaultState(), SET_BLOCK_FLAGS);
						}
					} else {
						world.setBlockState(center.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
					}
				}
				world.setBlockState(center.add(x, wallHeight + 5, z), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int y = 1; y <= wallHeight + 4; y++) {
			world.setBlockState(center.add(cornerX - sx, y, cornerZ - sz), Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, sx > 0 ? Direction.WEST : Direction.EAST), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(cornerX, y, cornerZ - sz), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(center.add(cornerX, wallHeight + 6, cornerZ), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildCoreHallPortico(ServerWorld world, BlockPos center, int half, int wallHeight) {
		for (int x : new int[] {-5, -3, 3, 5}) {
			for (int y = 1; y <= wallHeight - 1; y++) {
				world.setBlockState(center.add(x, y, half + 2), (y == wallHeight - 1 ? Blocks.SMOOTH_SANDSTONE : Blocks.QUARTZ_PILLAR).getDefaultState(), SET_BLOCK_FLAGS);
			}
			world.setBlockState(center.add(x, wallHeight, half + 2), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int x = -6; x <= 6; x++) {
			world.setBlockState(center.add(x, wallHeight, half + 2), Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(x, wallHeight + 1, half + 2), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int x = -4; x <= 4; x++) {
			int archY = wallHeight - Math.max(0, Math.abs(x) - 1);
			for (int y = archY; y <= wallHeight + 1; y++) {
				world.setBlockState(center.add(x, y, half + 3), (y == wallHeight + 1 ? Blocks.RED_TERRACOTTA : Blocks.SMOOTH_SANDSTONE).getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x : new int[] {-8, 8}) {
			for (int y = 1; y <= 6; y++) {
				world.setBlockState(center.add(x, y, half + 4), y == 6 ? Blocks.GOLD_BLOCK.getDefaultState() : Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
			}
			world.setBlockState(center.add(x, 3, half + 5), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(x, 1, half + 3), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int z = half + 1; z <= half + 3; z++) {
			world.setBlockState(center.add(0, 1, z), Blocks.RED_CARPET.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(-1, 1, z), Blocks.RED_CARPET.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(1, 1, z), Blocks.RED_CARPET.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildCoreHallGallery(ServerWorld world, BlockPos center, int half, int wallHeight, int level) {
		int galleryY = Math.max(5, wallHeight - 2);
		for (int x = -half + 2; x <= half - 2; x++) {
			for (int z : new int[] {-half + 2, half - 2}) {
				if (Math.abs(x) <= 3) {
					continue;
				}
				world.setBlockState(center.add(x, galleryY, z), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
				if (Math.floorMod(x, 2) == 0 || level >= 3) {
					world.setBlockState(center.add(x, galleryY + 1, z), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
				if (level >= 3 && Math.floorMod(x, 4) == 0) {
					world.setBlockState(center.add(x, galleryY + 1, z - Integer.signum(z)), Blocks.DARK_OAK_STAIRS.getDefaultState().with(StairsBlock.FACING, z > 0 ? Direction.SOUTH : Direction.NORTH), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int z = -half + 3; z <= half - 3; z++) {
			for (int x : new int[] {-half + 2, half - 2}) {
				if (Math.abs(z) <= 3) {
					continue;
				}
				world.setBlockState(center.add(x, galleryY, z), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
				if (Math.floorMod(z, 2) == 0 || level >= 3) {
					world.setBlockState(center.add(x, galleryY + 1, z), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
				if (level >= 3 && Math.floorMod(z, 4) == 0) {
					world.setBlockState(center.add(x - Integer.signum(x), galleryY + 1, z), Blocks.DARK_OAK_STAIRS.getDefaultState().with(StairsBlock.FACING, x > 0 ? Direction.EAST : Direction.WEST), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int y = 1; y <= galleryY + 1; y++) {
			world.setBlockState(center.add(-half + 1, y, -half + 2), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(-half + 2, y, -half + 2), Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.EAST), SET_BLOCK_FLAGS);
		}
		for (int x = -half + 4; x <= half - 4; x += 4) {
			world.setBlockState(center.add(x, galleryY + 2, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int z = -half + 4; z <= half - 4; z += 4) {
			world.setBlockState(center.add(0, galleryY + 2, z), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildCoreHallRoof(ServerWorld world, BlockPos center, int half, int roofY, int level) {
		for (int x = -half - 2; x <= half + 2; x++) {
			world.setBlockState(center.add(x, roofY, -half - 2), Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.NORTH), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(x, roofY, half + 2), Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
		}
		for (int z = -half - 1; z <= half + 1; z++) {
			world.setBlockState(center.add(-half - 2, roofY, z), Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.WEST), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(half + 2, roofY, z), Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.EAST), SET_BLOCK_FLAGS);
		}
		for (int layer = 0; layer <= 4; layer++) {
			int min = -half - 1 + layer;
			int max = half + 1 - layer;
			int y = roofY + layer;
			for (int x = min; x <= max; x++) {
				world.setBlockState(center.add(x, y, min), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(center.add(x, y, max), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
			}
			for (int z = min + 1; z <= max - 1; z++) {
				world.setBlockState(center.add(min, y, z), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(center.add(max, y, z), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				if (Math.abs(x) + Math.abs(z) <= 5) {
					world.setBlockState(center.add(x, roofY + 4, z), Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
				}
				if (Math.abs(x) + Math.abs(z) <= 3) {
					world.setBlockState(center.add(x, roofY + 5, z), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (Direction direction : Direction.Type.HORIZONTAL) {
			BlockPos spire = center.offset(direction, half / 2);
			for (int y = roofY + 4; y <= roofY + 6 + Math.min(1, level / 2); y++) {
				world.setBlockState(spire.up(y - 1), (y % 2 == 0 ? Blocks.SMOOTH_SANDSTONE : Blocks.RED_TERRACOTTA).getDefaultState(), SET_BLOCK_FLAGS);
			}
			world.setBlockState(spire.up(roofY + 6 + Math.min(1, level / 2)), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int y = roofY + 5; y <= roofY + 10 + Math.min(2, level); y++) {
			world.setBlockState(center.add(0, y, 0), y % 2 == 0 ? Blocks.GOLD_BLOCK.getDefaultState() : Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(center.add(0, roofY + 11 + Math.min(2, level), 0), Blocks.LIGHTNING_ROD.getDefaultState(), SET_BLOCK_FLAGS);
		if (level >= 4) {
			for (Direction direction : Direction.Type.HORIZONTAL) {
				world.setBlockState(center.offset(direction, 2).up(roofY + 9), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, direction), SET_BLOCK_FLAGS);
			}
		}
	}

	private static void buildCoreHallInterior(ServerWorld world, BlockPos center, int half, int wallHeight, int level) {
		for (int z = -half + 4; z <= half - 3; z++) {
			if (z != 0) {
				world.setBlockState(center.add(0, 1, z), Blocks.RED_CARPET.getDefaultState(), SET_BLOCK_FLAGS);
			}
			if (Math.abs(z) > 3) {
				world.setBlockState(center.add(-1, 1, z), Blocks.RED_CARPET.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(center.add(1, 1, z), Blocks.RED_CARPET.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -half + 4; x <= half - 4; x++) {
			if (Math.abs(x) > 3) {
				world.setBlockState(center.add(x, 1, 0), Blocks.YELLOW_CARPET.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -2; x <= 2; x++) {
			for (int z = -half + 2; z <= -half + 5; z++) {
				world.setBlockState(center.add(x, 1, z), Blocks.SMOOTH_SANDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		world.setBlockState(center.add(0, 2, -half + 3), Blocks.DARK_OAK_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(-1, 2, -half + 3), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(1, 2, -half + 3), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(0, 3, -half + 4), Blocks.RED_BANNER.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(-1, 3, -half + 4), Blocks.RED_BANNER.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(1, 3, -half + 4), Blocks.RED_BANNER.getDefaultState(), SET_BLOCK_FLAGS);
		for (int x = -3; x <= 3; x++) {
			world.setBlockState(center.add(x, 1, -half + 1), Blocks.RED_WOOL.getDefaultState(), SET_BLOCK_FLAGS);
			if (Math.abs(x) <= 2) {
				world.setBlockState(center.add(x, 2, -half + 1), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
			}
		}
		world.setBlockState(center.add(0, 1, -half + 5), Blocks.RED_CARPET.getDefaultState(), SET_BLOCK_FLAGS);
		KindomCityGenerator.placeCustomSign(world, center.add(0, 1, -half + 2), 8, "王座区", "王国议事");

		for (int x = -4; x <= 4; x++) {
			for (int z = 4; z <= 8; z++) {
				Block block = (x == -4 || x == 4 || z == 4 || z == 8) ? Blocks.SMOOTH_SANDSTONE : Blocks.GREEN_CARPET;
				world.setBlockState(center.add(x, 1, z), block.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		world.setBlockState(center.add(-3, 1, 5), Blocks.SAND.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(-2, 1, 5), Blocks.SAND.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(-1, 1, 5), Blocks.BLUE_CARPET.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(0, 1, 5), Blocks.BLUE_CARPET.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(1, 1, 5), Blocks.GRASS_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(2, 1, 5), Blocks.GRASS_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(-2, 1, 7), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(2, 1, 7), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(-2, 2, 6), Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(0, 2, 6), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(2, 2, 6), Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(-3, 2, 5), Blocks.RED_BANNER.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(3, 2, 7), Blocks.YELLOW_BANNER.getDefaultState(), SET_BLOCK_FLAGS);
		KindomCityGenerator.placeCustomSign(world, center.add(0, 1, 9), 0, "战争沙盘", "战场推演");

		for (int z = -4; z <= 3; z += 2) {
			world.setBlockState(center.add(-half + 2, 1, z), Blocks.CARTOGRAPHY_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(-half + 3, 1, z), Blocks.LECTERN.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int z = -5; z <= 5; z += 2) {
			world.setBlockState(center.add(-half + 1, 2, z), Blocks.BOOKSHELF.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(-half + 1, 3, z), Blocks.RED_WALL_BANNER.getDefaultState().with(HorizontalFacingBlock.FACING, Direction.EAST), SET_BLOCK_FLAGS);
		}
		KindomCityGenerator.placeCustomSign(world, center.add(-half + 4, 1, -5), 4, "王国地图", "城池档案");

		for (int z = -4; z <= 4; z += 2) {
			world.setBlockState(center.add(half - 2, 1, z), Blocks.BARREL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(half - 3, 1, z), Blocks.CHEST.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(center.add(half - 4, 1, -5), Blocks.LECTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(half - 4, 1, -3), Blocks.BELL.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(half - 2, 1, -6), Blocks.IRON_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(half - 3, 1, -6), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
		KindomCityGenerator.placeCustomSign(world, center.add(half - 4, 1, 5), 12, "资源议事", "后勤账册");

		for (int x = -5; x <= 5; x++) {
			for (int z = -5; z <= 5; z++) {
				if (Math.abs(x) + Math.abs(z) == 6) {
					world.setBlockState(center.add(x, 1, z), Blocks.DARK_OAK_STAIRS.getDefaultState().with(StairsBlock.FACING, Math.abs(x) > Math.abs(z) ? (x > 0 ? Direction.WEST : Direction.EAST) : (z > 0 ? Direction.NORTH : Direction.SOUTH)), SET_BLOCK_FLAGS);
				} else if (Math.abs(x) + Math.abs(z) == 4) {
					world.setBlockState(center.add(x, 1, z), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (Direction direction : Direction.Type.HORIZONTAL) {
			BlockPos rail = center.offset(direction, 2).up();
			world.setBlockState(rail, Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (Direction direction : new Direction[] {Direction.NORTH, Direction.SOUTH}) {
			world.setBlockState(center.offset(direction, 3).offset(direction.rotateYClockwise(), 3).up(), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.offset(direction, 3).offset(direction.rotateYCounterclockwise(), 3).up(), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(center.add(-4, 1, -1), Blocks.LECTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(4, 1, 1), Blocks.CARTOGRAPHY_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(half - 4, 1, half - 6), Blocks.SMITHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(half - 6, 1, half - 6), Blocks.FLETCHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(half - 5, 1, half - 4), Blocks.GRINDSTONE.getDefaultState(), SET_BLOCK_FLAGS);
		buildInteriorWeaponRack(world, center.add(half - 3, 1, half - 4));
		KindomCityGenerator.placeCustomSign(world, center.add(half - 7, 1, half - 3), 12, "军事命令", "训练调度");
		world.setBlockState(center.add(-half + 4, 1, half - 6), Blocks.CARTOGRAPHY_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(-half + 6, 1, half - 6), Blocks.LECTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(center.add(-half + 5, 1, half - 4), Blocks.BOOKSHELF.getDefaultState(), SET_BLOCK_FLAGS);
		KindomCityGenerator.placeCustomSign(world, center.add(-half + 7, 1, half - 3), 4, "分城档案", "扩张管理");
		placeChandelier(world, center.add(0, wallHeight, 0));
		placeChandelier(world, center.add(-half + 4, wallHeight - 1, -half + 4));
		placeChandelier(world, center.add(half - 4, wallHeight - 1, -half + 4));
		placeChandelier(world, center.add(-half + 4, wallHeight - 1, half - 4));
		placeChandelier(world, center.add(half - 4, wallHeight - 1, half - 4));
		for (int x : new int[] {-half + 2, half - 2}) {
			for (int z = -half + 2; z <= half - 2; z += 4) {
				world.setBlockState(center.add(x, 2, z), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		if (level >= 3) {
			world.setBlockState(center.add(0, 1, half - 4), Blocks.IRON_TRAPDOOR.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(-1, 1, half - 4), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(1, 1, half - 4), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(0, 1, half - 3), Blocks.STONE_BRICK_STAIRS.getDefaultState().with(StairsBlock.FACING, Direction.SOUTH), SET_BLOCK_FLAGS);
			KindomCityGenerator.placeCustomSign(world, center.add(0, 1, half - 5), 0, "地下入口", "预留扩展");
		}
		if (level >= 4) {
			world.setBlockState(center.add(-2, 1, -half + 2), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(2, 1, -half + 2), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(center.add(0, 1, -half + 1), Blocks.IRON_TRAPDOOR.getDefaultState(), SET_BLOCK_FLAGS);
			KindomCityGenerator.placeCustomSign(world, center.add(0, 1, -half + 6), 8, "王国宝库", "王座密库");
		}
	}

	private static void buildCoreHallDoorSigns(ServerWorld world, BlockPos center, int half) {
		KindomCityGenerator.placeCustomSign(world, center.add(0, 1, half + 5), 0, "主入口", "王国大殿");
		KindomCityGenerator.placeCustomSign(world, center.add(half + 4, 1, 0), 12, "军事议事门", "兵营方向");
		KindomCityGenerator.placeCustomSign(world, center.add(-half - 4, 1, 0), 4, "后勤议事门", "仓库方向");
		KindomCityGenerator.placeCustomSign(world, center.add(0, 1, -half - 4), 8, "内政议事门", "民居方向");
	}

	private static void buildInteriorWeaponRack(ServerWorld world, BlockPos origin) {
		world.setBlockState(origin, Blocks.SMOOTH_STONE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.up(2), Blocks.RED_BANNER.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void placeChandelier(ServerWorld world, BlockPos origin) {
		world.setBlockState(origin, Blocks.CHAIN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.down(), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildFlatMilitaryRoof(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight, boolean logistics) {
		int roofY = wallHeight + 1;
		Block field = logistics ? Blocks.GREEN_TERRACOTTA : Blocks.RED_TERRACOTTA;
		for (int x = -halfX - 1; x <= halfX + 1; x++) {
			for (int z = -halfZ - 1; z <= halfZ + 1; z++) {
				boolean edge = Math.abs(x) == halfX + 1 || Math.abs(z) == halfZ + 1;
				world.setBlockState(origin.add(x, roofY, z), edge ? Blocks.GRAY_CONCRETE.getDefaultState() : field.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -halfX + 2; x <= halfX - 2; x += 4) {
			world.setBlockState(origin.add(x, roofY + 1, 0), Blocks.SMOOTH_STONE_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, roofY + 2, 0), Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int z = -halfZ + 1; z <= halfZ - 1; z += 3) {
			world.setBlockState(origin.add(-halfX - 1, roofY + 1, z), Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(halfX + 1, roofY + 1, z), Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, roofY + 3, 0), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildBarracksGrandRoof(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight, int level) {
		int roofY = wallHeight + 1;
		for (int layer = 0; layer <= 3; layer++) {
			int zMin = -halfZ - 1 + layer;
			int zMax = halfZ + 1 - layer;
			int y = roofY + layer;
			for (int x = -halfX - 1; x <= halfX + 1; x++) {
				world.setBlockState(origin.add(x, y, zMin), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(origin.add(x, y, zMax), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
			}
			for (int z = zMin + 1; z <= zMax - 1; z++) {
				world.setBlockState(origin.add(-halfX - 1 + layer / 2, y, z), Blocks.GRAY_CONCRETE.getDefaultState(), SET_BLOCK_FLAGS);
				world.setBlockState(origin.add(halfX + 1 - layer / 2, y, z), Blocks.GRAY_CONCRETE.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -halfX + 2; x <= halfX - 2; x += 4) {
			world.setBlockState(origin.add(x, roofY + 4, 0), Blocks.STONE_BRICK_WALL.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int x : new int[] {-halfX - 1, halfX + 1}) {
			for (int z : new int[] {-halfZ - 1, halfZ + 1}) {
				for (int y = roofY; y <= roofY + 3 + Math.min(1, level / 2); y++) {
					world.setBlockState(origin.add(x, y, z), (y == roofY ? Blocks.STONE_BRICKS : Blocks.SMOOTH_SANDSTONE).getDefaultState(), SET_BLOCK_FLAGS);
				}
				world.setBlockState(origin.add(x, roofY + 4 + Math.min(1, level / 2), z), Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
	}

	private static void buildLogisticsLoadingFront(ServerWorld world, BlockPos origin, int halfX, int halfZ, int level) {
		for (int x = -halfX - 1; x <= halfX + 1; x++) {
			for (int z = halfZ + 1; z <= halfZ + 4; z++) {
				BlockPos ground = origin.add(x, -1, z);
				placeGround(world, ground, Math.abs(x) == halfX + 1 ? Blocks.STONE_BRICKS : Blocks.SMOOTH_STONE);
			}
		}
		for (int x : new int[] {-halfX + 1, halfX - 1}) {
			for (int y = 0; y <= 3; y++) {
				world.setBlockState(origin.add(x, y, halfZ + 2), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -halfX + 1; x <= halfX - 1; x++) {
			world.setBlockState(origin.add(x, 4, halfZ + 2), Blocks.GREEN_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
			if (Math.floorMod(x, 4) == 0) {
				world.setBlockState(origin.add(x, 0, halfZ + 3), Blocks.YELLOW_CARPET.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		world.setBlockState(origin.add(-halfX, 2, halfZ + 2), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(halfX, 2, halfZ + 2), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		if (level >= 2) {
			buildCargoCrane(world, origin.add(-halfX + 1, 0, halfZ + 2));
		}
	}

	private static void buildCargoCrane(ServerWorld world, BlockPos origin) {
		for (int y = 0; y <= 5; y++) {
			world.setBlockState(origin.up(y), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int x = 0; x <= 5; x++) {
			world.setBlockState(origin.add(x, 5, 0), Blocks.IRON_BARS.getDefaultState(), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(5, 4, 0), Blocks.CHAIN.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(5, 3, 0), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void buildLogisticsMezzanine(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight, int level) {
		int deckY = Math.min(4, Math.max(3, wallHeight - 3));
		for (int z : new int[] {-halfZ + 1, halfZ - 1}) {
			for (int x = -halfX + 3; x <= halfX - 3; x++) {
				world.setBlockState(origin.add(x, deckY, z), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
				if (Math.floorMod(x, 2) == 0) {
					world.setBlockState(origin.add(x, deckY + 1, z), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int y = 1; y <= deckY + 1; y++) {
			world.setBlockState(origin.add(halfX - 1, y, -halfZ + 1), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(halfX - 2, y, -halfZ + 1), Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.WEST), SET_BLOCK_FLAGS);
		}
		for (int x = -halfX + 4; x <= halfX - 4; x += 4) {
			world.setBlockState(origin.add(x, deckY + 2, -halfZ + 2), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(x, deckY + 2, halfZ - 2), Blocks.LANTERN.getDefaultState(), SET_BLOCK_FLAGS);
		}
		if (level >= 3) {
			world.setBlockState(origin.add(0, deckY, -halfZ + 1), Blocks.SMITHING_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(2, deckY, -halfZ + 1), Blocks.ANVIL.getDefaultState(), SET_BLOCK_FLAGS);
		}
	}

	private static void buildBarracksMezzanine(ServerWorld world, BlockPos origin, int halfX, int halfZ, int wallHeight, int level) {
		int deckY = Math.min(4, Math.max(3, wallHeight - 3));
		for (int x : new int[] {-halfX + 2, halfX - 2}) {
			for (int z = -halfZ + 1; z <= halfZ - 1; z++) {
				world.setBlockState(origin.add(x, deckY, z), Blocks.OAK_SLAB.getDefaultState(), SET_BLOCK_FLAGS);
				if (Math.floorMod(z, 2) == 0) {
					world.setBlockState(origin.add(x, deckY + 1, z), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
		for (int y = 1; y <= deckY + 1; y++) {
			world.setBlockState(origin.add(-halfX + 1, y, -halfZ + 1), Blocks.STONE_BRICKS.getDefaultState(), SET_BLOCK_FLAGS);
			world.setBlockState(origin.add(-halfX + 2, y, -halfZ + 1), Blocks.LADDER.getDefaultState().with(LadderBlock.FACING, Direction.EAST), SET_BLOCK_FLAGS);
		}
		world.setBlockState(origin.add(0, deckY, -halfZ + 1), Blocks.CARTOGRAPHY_TABLE.getDefaultState(), SET_BLOCK_FLAGS);
		world.setBlockState(origin.add(1, deckY, -halfZ + 1), Blocks.LECTERN.getDefaultState(), SET_BLOCK_FLAGS);
		if (level >= 2) {
			buildInteriorWeaponRack(world, origin.add(-halfX + 2, deckY, halfZ - 2));
			buildInteriorWeaponRack(world, origin.add(halfX - 2, deckY, halfZ - 2));
		}
	}

	private static void buildBarracksFrontParade(ServerWorld world, BlockPos origin, int halfX, int halfZ, int level) {
		for (int x = -halfX; x <= halfX; x++) {
			for (int z = halfZ + 1; z <= halfZ + 5; z++) {
				BlockPos ground = origin.add(x, -1, z);
				placeGround(world, ground, (Math.abs(x) == halfX || z == halfZ + 5) ? Blocks.COARSE_DIRT : Blocks.SMOOTH_STONE);
			}
		}
		for (int x = -halfX + 2; x <= halfX - 2; x += 4) {
			world.setBlockState(origin.add(x, 0, halfZ + 4), Blocks.TARGET.getDefaultState(), SET_BLOCK_FLAGS);
		}
		for (int x : new int[] {-halfX, halfX}) {
			for (int y = 0; y <= 4; y++) {
				world.setBlockState(origin.add(x, y, halfZ + 1), Blocks.OAK_FENCE.getDefaultState(), SET_BLOCK_FLAGS);
			}
			world.setBlockState(origin.add(x, 5, halfZ + 1), Blocks.RED_BANNER.getDefaultState(), SET_BLOCK_FLAGS);
		}
		if (level >= 2) {
			buildSandbagLine(world, origin.add(-halfX + 1, 1, halfZ + 6), Direction.EAST, halfX * 2 - 1);
		}
	}

	private static void buildWatchtowerRoof(ServerWorld world, BlockPos origin, int radius, int height, int level) {
		int roofY = height + 2;
		for (int x = -radius + 1; x <= radius - 1; x++) {
			for (int z = -radius + 1; z <= radius - 1; z++) {
				boolean edge = Math.abs(x) == radius - 1 || Math.abs(z) == radius - 1;
				world.setBlockState(origin.add(x, roofY, z), edge ? Blocks.GRAY_CONCRETE.getDefaultState() : Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		for (int x = -radius + 2; x <= radius - 2; x++) {
			for (int z = -radius + 2; z <= radius - 2; z++) {
				world.setBlockState(origin.add(x, roofY + 1, z), Blocks.RED_TERRACOTTA.getDefaultState(), SET_BLOCK_FLAGS);
			}
		}
		world.setBlockState(origin.add(0, roofY + 2, 0), level >= 3 ? Blocks.LIGHTNING_ROD.getDefaultState() : Blocks.GOLD_BLOCK.getDefaultState(), SET_BLOCK_FLAGS);
	}

	private static void clearVolume(ServerWorld world, BlockPos origin, int minX, int maxX, int minZ, int maxZ, int minY, int maxY) {
		for (int x = minX; x <= maxX; x++) {
			for (int z = minZ; z <= maxZ; z++) {
				for (int y = minY; y <= maxY; y++) {
					world.setBlockState(origin.add(x, y, z), Blocks.AIR.getDefaultState(), SET_BLOCK_FLAGS);
				}
			}
		}
	}

	private static boolean isOuterEdge(int x, int z, int halfX, int halfZ) {
		return Math.abs(x) == halfX || Math.abs(z) == halfZ;
	}

	private static boolean isEntrance(int x, int z, int halfX, int halfZ, Direction facing) {
		return switch (facing) {
			case SOUTH -> z == halfZ && Math.abs(x) <= 1;
			case NORTH -> z == -halfZ && Math.abs(x) <= 1;
			case EAST -> x == halfX && Math.abs(z) <= 1;
			case WEST -> x == -halfX && Math.abs(z) <= 1;
			default -> false;
		};
	}

	private static void placeGround(ServerWorld world, BlockPos ground, Block block) {
		world.setBlockState(ground, block.getDefaultState(), SET_BLOCK_FLAGS);
		BlockPos cursor = ground.down();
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
}
