package com.zoyluo.kindom.entity;

import com.zoyluo.kindom.data.KindomStore;
import com.zoyluo.kindom.data.KingdomData;
import com.zoyluo.kindom.data.CityData;
import com.zoyluo.kindom.gameplay.ArmyGroupService;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.LookAroundGoal;
import net.minecraft.entity.ai.goal.LookAtEntityGoal;
import net.minecraft.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.entity.ai.goal.WanderAroundFarGoal;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Optional;
import java.util.UUID;

public abstract class AbstractKingdomSoldierEntity extends PathAwareEntity {
	private static final String KINGDOM_ID_KEY = "KingdomId";
	private static final String CITY_ID_KEY = "CityId";
	private static final double ENEMY_SCAN_RANGE = 48.0D;

	private UUID kingdomId;
	private UUID cityId;

	protected AbstractKingdomSoldierEntity(EntityType<? extends PathAwareEntity> entityType, World world) {
		super(entityType, world);
	}

	public static DefaultAttributeContainer.Builder createSoldierAttributes(double health, double attackDamage, double armor, double movementSpeed, double followRange) {
		return PathAwareEntity.createMobAttributes()
				.add(EntityAttributes.MAX_HEALTH, health)
				.add(EntityAttributes.MOVEMENT_SPEED, movementSpeed)
				.add(EntityAttributes.ATTACK_DAMAGE, attackDamage)
				.add(EntityAttributes.ARMOR, armor)
				.add(EntityAttributes.FOLLOW_RANGE, followRange);
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(1, new MeleeAttackGoal(this, 1.1D, true));
		this.goalSelector.add(7, new WanderAroundFarGoal(this, 0.85D));
		this.goalSelector.add(8, new LookAtEntityGoal(this, PlayerEntity.class, 8.0F));
		this.goalSelector.add(9, new LookAroundGoal(this));
	}

	@Override
	public void tick() {
		super.tick();
		if (!getWorld().isClient && age % 10 == 0 && (getTarget() == null || !getTarget().isAlive() || !isEnemy(getTarget()))) {
			LivingEntity target = findNearestEnemy();
			if (target != null) {
				setTarget(target);
				getNavigation().startMovingTo(target, 1.15D);
			}
		}
		if (!getWorld().isClient && getTarget() != null && isEnemy(getTarget()) && squaredDistanceTo(getTarget()) > 4.0D) {
			getNavigation().startMovingTo(getTarget(), 1.15D);
		}
		if (!getWorld().isClient && getTarget() != null && !isEnemy(getTarget())) {
			setTarget(null);
			getNavigation().stop();
		}
		if (!getWorld().isClient && age % 20 == 0 && getTarget() == null && followArmyGroup()) {
			return;
		}
		if (!getWorld().isClient && age % 40 == 0 && getTarget() == null && !hasActiveArmyGroup()) {
			returnToAssignedCity();
		}
		if (!getWorld().isClient && age % 100 == 0) {
			KingdomEntityEquipment.applyForCity(this, cityId);
		}
	}

	@Override
	public void tickMovement() {
		super.tickMovement();
		if (!getWorld().isClient && getTarget() != null && getTarget().isAlive() && isEnemy(getTarget())) {
			getLookControl().lookAt(getTarget(), 30.0F, 30.0F);
			if (squaredDistanceTo(getTarget()) > 3.0D) {
				getNavigation().startMovingTo(getTarget(), 1.15D);
			}
		}
	}

	@Override
	public boolean canImmediatelyDespawn(double distanceSquared) {
		return false;
	}

	@Override
	public void onDeath(DamageSource damageSource) {
		super.onDeath(damageSource);
		if (!getWorld().isClient) {
			ArmyGroupService.removeUnit(getUuid());
		}
	}

	public UUID getKingdomId() {
		return kingdomId;
	}

	public void setKingdomId(UUID kingdomId) {
		this.kingdomId = kingdomId;
	}

	public UUID getCityId() {
		return cityId;
	}

	public void setCityId(UUID cityId) {
		this.cityId = cityId;
	}

	public void setOwnership(UUID kingdomId, UUID cityId) {
		this.kingdomId = kingdomId;
		this.cityId = cityId;
		if (!getWorld().isClient) {
			KingdomEntityEquipment.applyForCity(this, cityId);
		}
	}

	public void setKindomOwner(UUID kingdomId, UUID cityId) {
		setOwnership(kingdomId, cityId);
	}

	public boolean isEnemy(LivingEntity target) {
		if (target == this || kingdomId == null || !target.canTakeDamage()) {
			return false;
		}
		if (target instanceof AbstractKingdomSoldierEntity soldier) {
			return KindomStore.get().areEnemies(kingdomId, soldier.getKingdomId());
		}
		if (target instanceof PlayerEntity player) {
			if (player.isCreative() || player.isSpectator()) {
				return false;
			}
			Optional<KingdomData> targetKingdom = KindomStore.get().kingdomOfPlayer(player.getUuid());
			return targetKingdom.isPresent() && KindomStore.get().areEnemies(kingdomId, targetKingdom.get().id);
		}
		return KingdomEntityEquipment.isNightMonster(this, target, cityId);
	}

	@Override
	public boolean canTarget(LivingEntity target) {
		return super.canTarget(target) && isEnemy(target);
	}

	private LivingEntity findNearestEnemy() {
		double bestDistance = Double.MAX_VALUE;
		LivingEntity bestTarget = null;
		for (LivingEntity candidate : getWorld().getEntitiesByClass(LivingEntity.class, getBoundingBox().expand(ENEMY_SCAN_RANGE), this::isEnemy)) {
			double distance = squaredDistanceTo(candidate);
			if (distance < bestDistance) {
				bestDistance = distance;
				bestTarget = candidate;
			}
		}
		return bestTarget;
	}

	private void returnToAssignedCity() {
		if (cityId == null) {
			return;
		}
		Optional<CityData> city = KindomStore.get().cityById(cityId);
		if (city.isEmpty()) {
			return;
		}
		double dx = getX() - city.get().x;
		double dz = getZ() - city.get().z;
		double maxDistance = city.get().radius() * 1.5D;
		if (dx * dx + dz * dz > maxDistance * maxDistance) {
			getNavigation().startMovingTo(city.get().x + 0.5D, city.get().y, city.get().z + 0.5D, 1.0D);
		}
	}

	private boolean hasActiveArmyGroup() {
		return ArmyGroupService.groupForUnit(getUuid())
				.map(group -> !"驻守".equals(group.state) && group.targetWorldKey != null && !group.targetWorldKey.isBlank())
				.orElse(false);
	}

	private boolean followArmyGroup() {
		return ArmyGroupService.groupForUnit(getUuid()).map(group -> {
			if ("驻守".equals(group.state) || group.targetWorldKey == null || group.targetWorldKey.isBlank()) {
				return false;
			}
			if (!group.targetWorldKey.equals(getWorld().getRegistryKey().getValue().toString())) {
				return false;
			}
			BlockPos target = new BlockPos(group.targetX, group.targetY, group.targetZ);
			double stopDistance = "进攻".equals(group.state) ? 8.0D : 4.0D;
			if (squaredDistanceTo(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D) > stopDistance * stopDistance) {
				getNavigation().startMovingTo(target.getX() + 0.5D, target.getY(), target.getZ() + 0.5D, 1.05D);
				return true;
			}
			return false;
		}).orElse(false);
	}

	@Override
	public void writeCustomDataToNbt(NbtCompound nbt) {
		super.writeCustomDataToNbt(nbt);
		if (kingdomId != null) {
			nbt.putUuid(KINGDOM_ID_KEY, kingdomId);
		}
		if (cityId != null) {
			nbt.putUuid(CITY_ID_KEY, cityId);
		}
	}

	@Override
	public void readCustomDataFromNbt(NbtCompound nbt) {
		super.readCustomDataFromNbt(nbt);
		kingdomId = nbt.containsUuid(KINGDOM_ID_KEY) ? nbt.getUuid(KINGDOM_ID_KEY) : null;
		cityId = nbt.containsUuid(CITY_ID_KEY) ? nbt.getUuid(CITY_ID_KEY) : null;
		if (!getWorld().isClient) {
			KingdomEntityEquipment.applyForCity(this, cityId);
		}
	}
}
