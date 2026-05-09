package com.zoyluo.kindom.entity;

import com.zoyluo.kindom.data.CityBuilding;
import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.data.CityLayout;
import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import com.zoyluo.kindom.data.KingdomResource;
import com.zoyluo.kindom.generation.CityUpgradeBuilder;
import com.zoyluo.kindom.generation.KindomCityGenerator;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.passive.AnimalEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;

import java.util.Optional;

final class KingdomWorkerBehavior {
	private static final int SET_BLOCK_FLAGS = 3;
	private static final int RETURN_CHECK_TICKS = 40;
	private static final int FARM_WORK_TICKS = 100;
	private static final int ENGINEER_WORK_TICKS = 20 * 20;
	private static final int ANIMAL_WORK_TICKS = 20 * 45;
	private static final int STRUCTURE_MAINTENANCE_TICKS = 20 * 60;
	private static final int FARM_SCAN_RANGE = 7;
	private static final int FARM_FALLBACK_RANGE = 18;
	private static final double WORK_STOP_DISTANCE_SQUARED = 6.0D;

	private KingdomWorkerBehavior() {
	}

	static void tickResident(CitizenEntity entity) {
		if (entity.getWorld().isClient || entity.age % RETURN_CHECK_TICKS != 0 || entity.getTarget() != null) {
			return;
		}
		cityFor(entity).ifPresent(city -> {
			if (shouldReturn(entity, city)) {
				moveToCore(entity, city, 1.0D);
			}
		});
	}

	static void tickFarmer(FarmerEntity farmer) {
		if (farmer.getWorld().isClient || farmer.getWorld().isNight() || farmer.age % FARM_WORK_TICKS != 0 || farmer.getTarget() != null) {
			return;
		}
		Optional<CityData> city = cityFor(farmer);
		if (city.isEmpty() || shouldReturn(farmer, city.get())) {
			return;
		}
		Optional<KingdomData> kingdom = KindomStore.get().kingdomById(city.get().kingdomId);
		if (kingdom.isEmpty()) {
			return;
		}
		ServerWorld world = (ServerWorld) farmer.getWorld();
		BlockPos farmCenter = farmCenter(city.get());
		BlockPos workPos = findMatureCrop(world, farmer.getBlockPos(), FARM_SCAN_RANGE)
				.or(() -> findPlantableFarmland(world, farmer.getBlockPos(), FARM_SCAN_RANGE))
				.or(() -> findMatureCrop(world, farmCenter, FARM_FALLBACK_RANGE))
				.or(() -> findPlantableFarmland(world, farmCenter, FARM_FALLBACK_RANGE))
				.orElse(null);
		if (workPos == null) {
			if (tendAnimals(world, farmer, city.get(), kingdom.get())) {
				KindomStore.get().save();
				return;
			}
			kingdom.get().add(KingdomResource.FOOD, 1);
			KindomStore.get().save();
			return;
		}
		if (farmer.squaredDistanceTo(workPos.getX() + 0.5D, workPos.getY(), workPos.getZ() + 0.5D) > WORK_STOP_DISTANCE_SQUARED) {
			farmer.getNavigation().startMovingTo(workPos.getX() + 0.5D, workPos.getY(), workPos.getZ() + 0.5D, 0.85D);
			return;
		}
		if (harvestCrop(world, workPos)) {
			kingdom.get().add(KingdomResource.FOOD, 3);
			KindomStore.get().save();
		} else if (plantWheat(world, workPos)) {
			kingdom.get().add(KingdomResource.FOOD, 1);
			KindomStore.get().save();
		}
	}

	static void tickEngineer(EngineerEntity engineer) {
		if (engineer.getWorld().isClient || engineer.age % ENGINEER_WORK_TICKS != 0 || engineer.getTarget() != null) {
			return;
		}
		Optional<CityData> city = cityFor(engineer);
		if (city.isEmpty() || shouldReturn(engineer, city.get())) {
			return;
		}
		Optional<KingdomData> kingdom = KindomStore.get().kingdomById(city.get().kingdomId);
		if (kingdom.isEmpty()) {
			return;
		}
		if (engineer.squaredDistanceTo(city.get().x + 0.5D, city.get().y, city.get().z + 0.5D) > 64.0D) {
			moveToCore(engineer, city.get(), 1.0D);
			return;
		}
		if (city.get().coreHealth >= city.get().maxHealth()) {
			maintainStructures((ServerWorld) engineer.getWorld(), engineer, city.get(), kingdom.get());
			return;
		}
		if (!canPayRepair(kingdom.get())) {
			return;
		}
		kingdom.get().add(KingdomResource.STONE, -4);
		kingdom.get().add(KingdomResource.IRON, -1);
		kingdom.get().add(KingdomResource.COIN, -2);
		int repair = Math.min(city.get().maxHealth() - city.get().coreHealth, 10 + city.get().level * 2);
		city.get().coreHealth += repair;
		city.get().captureProgress = Math.min(100, 100 - city.get().coreHealth * 100 / city.get().maxHealth());
		KindomStore.get().save();
	}

	private static boolean tendAnimals(ServerWorld world, FarmerEntity farmer, CityData city, KingdomData kingdom) {
		if (city.farmLevel < 2 || farmer.age % ANIMAL_WORK_TICKS != 0) {
			return false;
		}
		BlockPos pasture = pastureCenter(city);
		if (farmer.squaredDistanceTo(pasture.getX() + 0.5D, pasture.getY(), pasture.getZ() + 0.5D) > 100.0D) {
			farmer.getNavigation().startMovingTo(pasture.getX() + 0.5D, pasture.getY(), pasture.getZ() + 0.5D, 0.85D);
			return true;
		}
		Box pastureArea = new Box(pasture).expand(9.0D, 4.0D, 9.0D);
		int animals = world.getEntitiesByClass(AnimalEntity.class, pastureArea, animal -> animal.isAlive()).size();
		int cap = 2 + city.farmLevel * 2;
		if (animals >= cap) {
			kingdom.add(KingdomResource.FOOD, 2);
			return true;
		}
		EntityType<? extends AnimalEntity> type = switch ((farmer.age / ANIMAL_WORK_TICKS) % 4) {
			case 0 -> EntityType.COW;
			case 1 -> EntityType.SHEEP;
			case 2 -> EntityType.PIG;
			default -> EntityType.CHICKEN;
		};
		AnimalEntity animal = type.create(world, net.minecraft.entity.SpawnReason.COMMAND);
		if (animal == null) {
			return false;
		}
		int x = pasture.getX() + Math.floorMod(farmer.age / ANIMAL_WORK_TICKS, 5) - 2;
		int z = pasture.getZ() + Math.floorMod(farmer.age / (ANIMAL_WORK_TICKS * 2), 5) - 2;
		int y = world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, x, z);
		animal.refreshPositionAndAngles(x + 0.5D, y, z + 0.5D, 0.0F, 0.0F);
		world.spawnEntity(animal);
		kingdom.add(KingdomResource.FOOD, 1);
		return true;
	}

	private static void maintainStructures(ServerWorld world, EngineerEntity engineer, CityData city, KingdomData kingdom) {
		if (engineer.age % STRUCTURE_MAINTENANCE_TICKS != 0 || !canPayStructureMaintenance(kingdom)) {
			return;
		}
		kingdom.add(KingdomResource.STONE, -10);
		kingdom.add(KingdomResource.COIN, -4);
		if (city.wallLevel > 0) {
			CityUpgradeBuilder.apply(world, city, CityBuilding.WALL, city.wallLevel);
		}
		if (city.arrowTowerLevel > 0) {
			CityUpgradeBuilder.apply(world, city, CityBuilding.ARROW_TOWER, city.arrowTowerLevel);
		}
		KindomCityGenerator.repairCityRoads(world, city);
		KindomCityGenerator.repairCityGateRamp(world, city);
		KindomStore.get().save();
	}

	private static Optional<CityData> cityFor(CitizenEntity entity) {
		if (entity.getCityId() == null) {
			return Optional.empty();
		}
		return KindomStore.get().cityById(entity.getCityId())
				.filter(city -> entity.getWorld().getRegistryKey().getValue().toString().equals(city.worldKey));
	}

	private static boolean shouldReturn(PathAwareEntity entity, CityData city) {
		double dx = entity.getX() - city.x;
		double dz = entity.getZ() - city.z;
		double returnDistance = entity.getWorld().isNight() ? 8.0D : city.radius() * 1.25D;
		return dx * dx + dz * dz > returnDistance * returnDistance;
	}

	private static void moveToCore(PathAwareEntity entity, CityData city, double speed) {
		entity.getNavigation().startMovingTo(city.x + 0.5D, city.y, city.z + 0.5D, speed);
	}

	private static BlockPos farmCenter(CityData city) {
		return new BlockPos(city.x + CityLayout.FARM.getX(), city.y, city.z + CityLayout.FARM.getZ());
	}

	private static BlockPos pastureCenter(CityData city) {
		return new BlockPos(city.x + CityLayout.FARM.getX() - 12, city.y, city.z + CityLayout.FARM.getZ() + 14);
	}

	private static Optional<BlockPos> findMatureCrop(ServerWorld world, BlockPos center, int range) {
		return findWorkPos(world, center, range, KingdomWorkerBehavior::isMatureCrop);
	}

	private static Optional<BlockPos> findPlantableFarmland(ServerWorld world, BlockPos center, int range) {
		return findWorkPos(world, center, range, KingdomWorkerBehavior::isPlantableFarmland);
	}

	private static Optional<BlockPos> findWorkPos(ServerWorld world, BlockPos center, int range, BlockPredicate predicate) {
		BlockPos best = null;
		double bestDistance = Double.MAX_VALUE;
		for (BlockPos candidate : BlockPos.iterate(center.add(-range, -2, -range), center.add(range, 2, range))) {
			if (!predicate.test(world, candidate)) {
				continue;
			}
			double distance = candidate.getSquaredDistance(center);
			if (distance < bestDistance) {
				bestDistance = distance;
				best = candidate.toImmutable();
			}
		}
		return Optional.ofNullable(best);
	}

	private static boolean isMatureCrop(ServerWorld world, BlockPos pos) {
		BlockState state = world.getBlockState(pos);
		return state.getBlock() instanceof CropBlock crop && crop.isMature(state);
	}

	private static boolean isPlantableFarmland(ServerWorld world, BlockPos pos) {
		return world.getBlockState(pos).isOf(Blocks.FARMLAND) && world.getBlockState(pos.up()).isAir();
	}

	private static boolean harvestCrop(ServerWorld world, BlockPos pos) {
		BlockState state = world.getBlockState(pos);
		if (!(state.getBlock() instanceof CropBlock crop) || !crop.isMature(state)) {
			return false;
		}
		world.setBlockState(pos, state.getBlock().getDefaultState(), SET_BLOCK_FLAGS);
		return true;
	}

	private static boolean plantWheat(ServerWorld world, BlockPos farmlandPos) {
		if (!isPlantableFarmland(world, farmlandPos)) {
			return false;
		}
		world.setBlockState(farmlandPos.up(), Blocks.WHEAT.getDefaultState(), SET_BLOCK_FLAGS);
		return true;
	}

	private static boolean canPayRepair(KingdomData kingdom) {
		return kingdom.get(KingdomResource.STONE) >= 4
				&& kingdom.get(KingdomResource.IRON) >= 1
				&& kingdom.get(KingdomResource.COIN) >= 2;
	}

	private static boolean canPayStructureMaintenance(KingdomData kingdom) {
		return kingdom.get(KingdomResource.STONE) >= 10
				&& kingdom.get(KingdomResource.COIN) >= 4;
	}

	private interface BlockPredicate {
		boolean test(ServerWorld world, BlockPos pos);
	}
}
