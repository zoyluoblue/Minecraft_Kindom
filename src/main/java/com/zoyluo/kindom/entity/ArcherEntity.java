package com.zoyluo.kindom.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.World;

public class ArcherEntity extends AbstractKingdomSoldierEntity {
	private int rangedCooldown = 0;

	public ArcherEntity(EntityType<? extends PathAwareEntity> entityType, World world) {
		super(entityType, world);
		equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
	}

	public static DefaultAttributeContainer.Builder createArcherAttributes() {
		return createSoldierAttributes(16.0D, 2.0D, 1.0D, 0.29D, 40.0D);
	}

	public static DefaultAttributeContainer.Builder createAttributes() {
		return createArcherAttributes();
	}

	@Override
	public void tick() {
		super.tick();
		if (rangedCooldown > 0) {
			rangedCooldown--;
		}
		LivingEntity target = getTarget();
		if (!getWorld().isClient && target != null && target.isAlive() && isEnemy(target) && rangedCooldown <= 0) {
			double distance = squaredDistanceTo(target);
			if (distance >= 16.0D && distance <= 400.0D && getVisibilityCache().canSee(target)) {
				getLookControl().lookAt(target, 30.0F, 30.0F);
				target.damage((ServerWorld) getWorld(), getDamageSources().mobAttack(this), 4.0F);
				rangedCooldown = 35;
			}
		}
	}
}
