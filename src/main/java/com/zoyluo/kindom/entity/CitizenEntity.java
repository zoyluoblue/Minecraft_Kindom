package com.zoyluo.kindom.entity;

import com.zoyluo.kindom.data.KindomStore;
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
import net.minecraft.world.World;

import java.util.UUID;

public class CitizenEntity extends PathAwareEntity {
	private static final String KINGDOM_ID_KEY = "KingdomId";
	private static final String CITY_ID_KEY = "CityId";

	private UUID kingdomId;
	private UUID cityId;

	public CitizenEntity(EntityType<? extends PathAwareEntity> entityType, World world) {
		super(entityType, world);
	}

	public static DefaultAttributeContainer.Builder createAttributes() {
		return PathAwareEntity.createMobAttributes()
				.add(EntityAttributes.MAX_HEALTH, 20.0D)
				.add(EntityAttributes.MOVEMENT_SPEED, 0.25D)
				.add(EntityAttributes.FOLLOW_RANGE, 24.0D)
				.add(EntityAttributes.ATTACK_DAMAGE, 2.0D)
				.add(EntityAttributes.ARMOR, 0.0D);
	}

	@Override
	protected void initGoals() {
		this.goalSelector.add(1, new MeleeAttackGoal(this, 1.0D, true));
		this.goalSelector.add(6, new WanderAroundFarGoal(this, 0.75D));
		this.goalSelector.add(7, new LookAtEntityGoal(this, PlayerEntity.class, 8.0F));
		this.goalSelector.add(8, new LookAroundGoal(this));
	}

	public void setOwnership(UUID kingdomId, UUID cityId) {
		this.kingdomId = kingdomId;
		this.cityId = cityId;
		if (!getWorld().isClient) {
			KingdomEntityEquipment.applyForCity(this, cityId);
		}
	}

	public UUID getKingdomId() {
		return kingdomId;
	}

	public UUID getCityId() {
		return cityId;
	}

	@Override
	public void tick() {
		super.tick();
		if (getWorld().isClient) {
			return;
		}
		if (age % 10 == 0 && (getTarget() == null || !getTarget().isAlive() || !KingdomEntityEquipment.isNightMonster(this, getTarget(), cityId))) {
			LivingEntity target = KingdomEntityEquipment.findNearestNightMonster(this, cityId);
			if (target != null) {
				setTarget(target);
				getNavigation().startMovingTo(target, 1.0D);
			}
		}
		if (getTarget() != null && !KingdomEntityEquipment.isNightMonster(this, getTarget(), cityId)) {
			setTarget(null);
			getNavigation().stop();
		}
		if (getTarget() != null && getTarget().isAlive() && squaredDistanceTo(getTarget()) > 4.0D) {
			getNavigation().startMovingTo(getTarget(), 1.0D);
		}
		KingdomWorkerBehavior.tickResident(this);
		if (age % 100 == 0) {
			KingdomEntityEquipment.applyForCity(this, cityId);
		}
	}

	@Override
	public boolean canTarget(LivingEntity target) {
		return super.canTarget(target) && KingdomEntityEquipment.isNightMonster(this, target, cityId);
	}

	@Override
	public boolean canImmediatelyDespawn(double distanceSquared) {
		return false;
	}

	@Override
	public void onDeath(DamageSource damageSource) {
		super.onDeath(damageSource);
		if (getWorld().isClient || cityId == null) {
			return;
		}
		KindomStore.get().cityById(cityId).ifPresent(city -> {
			if (this instanceof FarmerEntity) {
				city.farmers = Math.max(0, city.farmers - 1);
			} else if (this instanceof EngineerEntity) {
				city.engineers = Math.max(0, city.engineers - 1);
			}
			KindomStore.get().save();
		});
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
