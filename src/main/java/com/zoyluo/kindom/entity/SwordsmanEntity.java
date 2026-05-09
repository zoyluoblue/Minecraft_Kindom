package com.zoyluo.kindom.entity;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.world.World;

public class SwordsmanEntity extends AbstractKingdomSoldierEntity {
	public SwordsmanEntity(EntityType<? extends PathAwareEntity> entityType, World world) {
		super(entityType, world);
		equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_SWORD));
	}

	public static DefaultAttributeContainer.Builder createSwordsmanAttributes() {
		return createSoldierAttributes(24.0D, 5.0D, 4.0D, 0.27D, 32.0D);
	}

	public static DefaultAttributeContainer.Builder createAttributes() {
		return createSwordsmanAttributes();
	}
}
