package com.github.alexthe666.rats.server.entity.ai.goal;

import com.github.alexthe666.rats.RatConfig;
import com.github.alexthe666.rats.RatsMod;
import com.github.alexthe666.rats.data.tags.RatsBlockTags;
import com.github.alexthe666.rats.registry.RatsItemRegistry;
import com.github.alexthe666.rats.server.entity.rat.DiggingRat;
import com.github.alexthe666.rats.server.misc.RatPathingHelper;
import com.github.alexthe666.rats.server.misc.RatUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

public class RatRaidChestsGoal extends RatMoveToBlockGoal {

	private final DiggingRat rat;

	public RatRaidChestsGoal(DiggingRat rat) {
		super(rat, 1.0F, 16);
		this.rat = rat;
	}

	@Override
	public boolean canUse() {
		if (!this.rat.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()) {
			return false;
		}
		if (!this.rat.canMove() || this.rat.getOwner() != null || !RatConfig.ratsStealItems) {
			return false;
		}
		return ForgeEventFactory.getMobGriefingEvent(this.rat.level(), this.rat) && super.canUse();
	}

	@Override
	public boolean canContinueToUse() {
		return super.canContinueToUse() && this.rat.getItemInHand(InteractionHand.MAIN_HAND).isEmpty();
	}

	@Override
	public void tick() {
		super.tick();
		if (this.isReachedTarget()) {
			BlockEntity entity = this.rat.level().getBlockEntity(this.blockPos);
			if (entity instanceof Container feeder) {

				BlockPos chestPos = this.blockPos;
            	Vec3 chestCenter = new Vec3(chestPos.getX() + 0.5, chestPos.getY() + 0.5, chestPos.getZ() + 0.5);

				double distance = this.rat.position().distanceToSqr(chestCenter);

				if (distance < 6.25F && distance > 2.72F) {
					this.toggleChestAt(feeder, chestPos, true);
					this.rat.level().playSound(null, this.blockPos, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS);
				}
				if (distance <= 2.89F) {
					this.toggleChestAt(feeder, chestPos, false);
					this.rat.level().playSound(null, this.blockPos, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS);
					ItemStack stack = RatUtils.getFoodFromInventory(feeder, this.rat.level().getRandom());
					if (stack != ItemStack.EMPTY) {
						ItemStack duplicate = stack.copy();
						duplicate.setCount(1);
						if (!this.rat.getItemInHand(InteractionHand.MAIN_HAND).isEmpty()) {
							this.rat.spawnAtLocation(this.rat.getItemInHand(InteractionHand.MAIN_HAND), 0.0F);
						}
						this.rat.setItemInHand(InteractionHand.MAIN_HAND, duplicate);
						stack.shrink(1);
						if (RatConfig.ratsContaminateFood && this.rat.getRandom().nextInt(3) == 0) {
							int slotToReplace = RatUtils.getContaminatedSlot(feeder, this.rat.level().getRandom());
							if (slotToReplace != -1) {
								if (feeder.getItem(slotToReplace).isEmpty()) {
									ItemStack stack1 = new ItemStack(RatsItemRegistry.CONTAMINATED_FOOD.get());
									feeder.setItem(slotToReplace, stack1);
								} else if (feeder.getItem(slotToReplace).is(RatsItemRegistry.CONTAMINATED_FOOD.get())) {
									feeder.getItem(slotToReplace).grow(1);
								}
							}
						}
						this.rat.setFleePos(this.blockPos);
					}
				}
			}
		}
	}

	@Override
	protected boolean isValidTarget(LevelReader reader, BlockPos pos) {
		BlockEntity block = reader.getBlockEntity(pos);

		if (!reader.getBlockState(pos).is(RatsBlockTags.UNRAIDABLE_CONTAINERS)) {
			if (block instanceof Container inventory) {
				if (!RatPathingHelper.canSeeOrDigToBlock(this.rat, pos)) return false;
				if (RatUtils.isBlockProtected(this.rat.level(), pos, this.rat)) return false;
				BlockEntity entity = reader.getBlockEntity(pos);
					try {
						//first lets check if the container has an ungenerated loot table. If so we don't want rats digging through those
						if (entity instanceof RandomizableContainerBlockEntity container && container.saveWithFullMetadata().contains(RandomizableContainerBlockEntity.LOOT_TABLE_TAG))
							return false;
						if (!inventory.isEmpty() && RatUtils.doesContainFood(inventory)) {
							return true;
						}
					} catch (Exception e) {
						RatsMod.LOGGER.warn("Rats stopped a {} from causing a crash during access", entity.getClass().getSimpleName(), e);
						return false;
					}
			}
		}
		return false;
	}

public void toggleChestAt(Container te, BlockPos pos, boolean open) {
    if (te instanceof ChestBlockEntity chest) {
        this.rat.level().blockEvent(pos, chest.getBlockState().getBlock(), 1, open ? 1 : 0);
    }
	if (te instanceof BarrelBlockEntity barrel) {
        this.rat.level().blockEvent(pos, barrel.getBlockState().getBlock(), 1, open ? 1 : 0);
    }
}
}
