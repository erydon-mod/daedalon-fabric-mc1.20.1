package com.oliver.daedalon.mixin.client.axiom;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.oliver.daedalon.item.DaedalonBlockPick;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "com.moulberry.axiom.GeneralGameFeatures", remap = false)
abstract class PropertyPickMixin {
    @WrapOperation(method = "tryAxiomPickBlock", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/block/Block;getPickStack(Lnet/minecraft/world/BlockView;Lnet/minecraft/util/math/BlockPos;Lnet/minecraft/block/BlockState;)Lnet/minecraft/item/ItemStack;"))
    private static ItemStack daedalon$pickStack(Block block, BlockView world, BlockPos pos, BlockState state,
                                              Operation<ItemStack> original, @Local(argsOnly = true, ordinal = 2) boolean copy) {
        return DaedalonBlockPick.owns(state) ? DaedalonBlockPick.pick(world, pos, state, copy)
                : original.call(block, world, pos, state);
    }

    // The item already carries the owner's state, including when the aimed cell was a helper.
    @ModifyVariable(method = "tryAxiomPickBlock", at = @At("LOAD"), index = 5, argsOnly = true)
    private static boolean daedalon$keepOwnerProperties(boolean copy, @Local(index = 6) BlockState state) {
        return copy && !DaedalonBlockPick.owns(state);
    }

    @WrapOperation(method = "tryAxiomPickBlock", at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/world/World;getBlockEntity(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/entity/BlockEntity;"))
    private static BlockEntity daedalon$keepOwnerData(World world, BlockPos pos, Operation<BlockEntity> original) {
        return DaedalonBlockPick.owns(world.getBlockState(pos)) ? null : original.call(world, pos);
    }
}
