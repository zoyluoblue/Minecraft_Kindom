package com.zoyluo.kindom.entity;

import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.data.CityTaskPolicy;
import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;

import java.util.Optional;
import java.util.UUID;

public final class KingdomEntityEquipment {
	private static final double MONSTER_SCAN_RANGE = 32.0D;

	private KingdomEntityEquipment() {
	}

	public static void applyForCity(PathAwareEntity entity, UUID cityId) {
		int level = levelFor(cityId);
		applyArmor(entity, level);
		applyWeapon(entity, level);
	}

	public static void refreshCityEntities(ServerWorld world, UUID cityId) {
		Optional<CityData> city = KindomStore.get().cityById(cityId);
		if (city.isEmpty()) {
			return;
		}
		double range = city.get().radius() + 128.0D;
		Box scanBox = new Box(city.get().x - range, world.getBottomY(), city.get().z - range, city.get().x + range, world.getBottomY() + 512.0D, city.get().z + range);
		for (LivingEntity entity : world.getEntitiesByClass(LivingEntity.class, scanBox, candidate -> belongsToCity(candidate, cityId))) {
			if (entity instanceof PathAwareEntity pathAware) {
				applyForCity(pathAware, cityId);
			}
		}
	}

	public static LivingEntity findNearestNightMonster(PathAwareEntity defender, UUID cityId) {
		if (cityId == null || !defender.getWorld().isNight()) {
			return null;
		}
		double bestDistance = Double.MAX_VALUE;
		LivingEntity bestTarget = null;
		double scanRange = nightMonsterScanRange(cityId);
		for (LivingEntity candidate : defender.getWorld().getEntitiesByClass(LivingEntity.class, defender.getBoundingBox().expand(scanRange), target -> isNightMonster(defender, target, cityId))) {
			double distance = defender.squaredDistanceTo(candidate);
			if (distance < bestDistance) {
				bestDistance = distance;
				bestTarget = candidate;
			}
		}
		return bestTarget;
	}

	public static boolean isNightMonster(PathAwareEntity defender, LivingEntity target, UUID cityId) {
		if (cityId == null || target == defender || !defender.getWorld().isNight() || !target.canTakeDamage()) {
			return false;
		}
		if (!(target instanceof HostileEntity)) {
			return false;
		}
		Optional<CityData> city = KindomStore.get().cityById(cityId);
		if (city.isEmpty()) {
			return true;
		}
		double dx = target.getX() - city.get().x;
		double dz = target.getZ() - city.get().z;
		double defendRadius = city.get().radius() + 24.0D;
		return dx * dx + dz * dz <= defendRadius * defendRadius;
	}

	private static double nightMonsterScanRange(UUID cityId) {
		Optional<CityData> city = KindomStore.get().cityById(cityId);
		if (city.isEmpty()) {
			return MONSTER_SCAN_RANGE;
		}
		CityTaskPolicy policy = CityTaskPolicy.from(city.get().taskPolicy);
		return switch (policy) {
			case DEFENSE -> 48.0D;
			case REPAIR -> 36.0D;
			case PRODUCTION -> 24.0D;
			case BALANCED -> MONSTER_SCAN_RANGE;
		};
	}

	private static boolean belongsToCity(LivingEntity entity, UUID cityId) {
		if (entity instanceof AbstractKingdomSoldierEntity soldier) {
			return cityId.equals(soldier.getCityId());
		}
		if (entity instanceof CitizenEntity citizen) {
			return cityId.equals(citizen.getCityId());
		}
		return false;
	}

	private static int levelFor(UUID cityId) {
		if (cityId == null) {
			return 1;
		}
		Optional<CityData> city = KindomStore.get().cityById(cityId);
		if (city.isEmpty()) {
			return 1;
		}
		int level = city.get().level;
		Optional<KingdomData> kingdom = KindomStore.get().kingdomById(city.get().kingdomId);
		if (kingdom.isPresent()) {
			level = Math.max(level, kingdom.get().level);
		}
		return Math.max(1, Math.min(4, level));
	}

	private static void applyArmor(PathAwareEntity entity, int level) {
		entity.equipStack(EquipmentSlot.HEAD, new ItemStack(armor(level, EquipmentSlot.HEAD)));
		entity.equipStack(EquipmentSlot.CHEST, new ItemStack(armor(level, EquipmentSlot.CHEST)));
		entity.equipStack(EquipmentSlot.LEGS, new ItemStack(armor(level, EquipmentSlot.LEGS)));
		entity.equipStack(EquipmentSlot.FEET, new ItemStack(armor(level, EquipmentSlot.FEET)));
	}

	private static void applyWeapon(PathAwareEntity entity, int level) {
		if (entity instanceof ArcherEntity) {
			entity.equipStack(EquipmentSlot.MAINHAND, new ItemStack(level >= 2 ? Items.CROSSBOW : Items.BOW));
		} else if (entity instanceof MilitiaEntity) {
			entity.equipStack(EquipmentSlot.MAINHAND, new ItemStack(axe(level)));
		} else if (entity instanceof SwordsmanEntity) {
			entity.equipStack(EquipmentSlot.MAINHAND, new ItemStack(sword(level)));
		} else if (entity instanceof FarmerEntity) {
			entity.equipStack(EquipmentSlot.MAINHAND, new ItemStack(hoe(level)));
		} else if (entity instanceof EngineerEntity) {
			entity.equipStack(EquipmentSlot.MAINHAND, new ItemStack(pickaxe(level)));
		} else if (entity instanceof CitizenEntity) {
			entity.equipStack(EquipmentSlot.MAINHAND, new ItemStack(sword(level)));
		}
	}

	private static Item armor(int level, EquipmentSlot slot) {
		return switch (level) {
			case 2 -> switch (slot) {
				case HEAD -> Items.IRON_HELMET;
				case CHEST -> Items.IRON_CHESTPLATE;
				case LEGS -> Items.IRON_LEGGINGS;
				case FEET -> Items.IRON_BOOTS;
				default -> Items.AIR;
			};
			case 3 -> switch (slot) {
				case HEAD -> Items.DIAMOND_HELMET;
				case CHEST -> Items.DIAMOND_CHESTPLATE;
				case LEGS -> Items.DIAMOND_LEGGINGS;
				case FEET -> Items.DIAMOND_BOOTS;
				default -> Items.AIR;
			};
			case 4 -> switch (slot) {
				case HEAD -> Items.NETHERITE_HELMET;
				case CHEST -> Items.NETHERITE_CHESTPLATE;
				case LEGS -> Items.NETHERITE_LEGGINGS;
				case FEET -> Items.NETHERITE_BOOTS;
				default -> Items.AIR;
			};
			default -> switch (slot) {
				case HEAD -> Items.LEATHER_HELMET;
				case CHEST -> Items.LEATHER_CHESTPLATE;
				case LEGS -> Items.LEATHER_LEGGINGS;
				case FEET -> Items.LEATHER_BOOTS;
				default -> Items.AIR;
			};
		};
	}

	private static Item sword(int level) {
		return switch (level) {
			case 2 -> Items.IRON_SWORD;
			case 3 -> Items.DIAMOND_SWORD;
			case 4 -> Items.NETHERITE_SWORD;
			default -> Items.WOODEN_SWORD;
		};
	}

	private static Item axe(int level) {
		return switch (level) {
			case 2 -> Items.IRON_AXE;
			case 3 -> Items.DIAMOND_AXE;
			case 4 -> Items.NETHERITE_AXE;
			default -> Items.WOODEN_AXE;
		};
	}

	private static Item hoe(int level) {
		return switch (level) {
			case 2 -> Items.IRON_HOE;
			case 3 -> Items.DIAMOND_HOE;
			case 4 -> Items.NETHERITE_HOE;
			default -> Items.WOODEN_HOE;
		};
	}

	private static Item pickaxe(int level) {
		return switch (level) {
			case 2 -> Items.IRON_PICKAXE;
			case 3 -> Items.DIAMOND_PICKAXE;
			case 4 -> Items.NETHERITE_PICKAXE;
			default -> Items.WOODEN_PICKAXE;
		};
	}
}
