package com.oliver.daedalon.gametest;

import com.oliver.daedalon.block.FountainBasinBlock;
import com.oliver.daedalon.block.FountainBasinPartBlock;
import com.oliver.daedalon.block.LanternBlock;
import com.oliver.daedalon.block.LanternPartBlock;
import com.oliver.daedalon.block.entity.FountainBasinBlockEntity;
import com.oliver.daedalon.item.DaedalonBlockPick;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.AutomaticItemPlacementContext;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

public final class PropertyPickGameTests {
    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void pickMountedLanternFromItsLowerCell(TestContext test) {
        ServerWorld world = test.getWorld();
        BlockPos src = test.getAbsolutePos(new BlockPos(2, 46, 2));
        BlockPos dst = src.up(8);
        world.removeBlock(src, false);
        world.removeBlock(dst, false);
        BlockState mounted = LanternBlock.withLight(state("glacium_aged_gothic_lantern"), LanternBlock.Light.LOW)
                .with(LanternBlock.MOUNT, LanternBlock.Mount.WALL).with(LanternBlock.FACING, Direction.WEST);
        world.setBlockState(src, mounted, Block.NOTIFY_ALL);
        BlockState helper = world.getBlockState(src.down());
        test.assertTrue(helper.getBlock() instanceof LanternPartBlock, "Wall lantern needs a lower helper");
        ItemStack plain = DaedalonBlockPick.pick(world, src.down(), helper, false);
        test.assertTrue(plain.isOf(mounted.getBlock().asItem()) && !plain.hasNbt(), "Middle pick should be a plain lantern");
        ItemStack copy = DaedalonBlockPick.pick(world, src.down(), helper, true);
        world.setBlockState(dst.down(), Blocks.OBSIDIAN.getDefaultState());
        test.assertFalse(place(world, dst, copy.copy()), "A wall lantern must fit below the anchor");
        test.assertTrue(world.isAir(dst) && world.getBlockState(dst.down()).isOf(Blocks.OBSIDIAN), "Blocked placement modified the destination");
        world.removeBlock(dst.down(), false);
        test.assertTrue(place(world, dst, copy), "Could not place copied lantern in open space");
        test.assertTrue(world.getBlockState(dst) == mounted && LanternPartBlock.isOwnedBy(world.getBlockState(dst.down()), dst.down(), dst),
                "Placed lantern lost its facing, wall mount, brightness or helper");
        test.complete();
    }

    @GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE)
    public void copyAssembledFountainFromItsRim(TestContext test) {
        ServerWorld world = test.getWorld();
        BlockPos src = test.getAbsolutePos(new BlockPos(2, 67, 2));
        BlockPos dst = src.up(12);
        world.removeBlock(src, false);
        world.removeBlock(dst, false);
        BlockState basin = state("aganite_" + FountainBasinBlock.Style.values()[0].idSuffix());
        BlockState plinth = state("aganite_astragalos_plinth");
        world.setBlockState(src, basin, Block.NOTIFY_ALL);
        FountainBasinBlockEntity source = (FountainBasinBlockEntity)world.getBlockEntity(src);
        for (int i = 0; i < 3; i++) source.addPlinthUse(plinth);
        test.assertTrue(source.bowlCount() == 2, "Fountain fixture must have two bowls");
        BlockPos rim = BlockPos.stream(src.add(-3, 0, -3), src.add(3, 0, 3))
                .filter(p -> FountainBasinPartBlock.isOwnedBy(world.getBlockState(p), p, src))
                .findFirst().orElseThrow().toImmutable();
        ItemStack plain = DaedalonBlockPick.pick(world, rim, world.getBlockState(rim), false);
        test.assertTrue(!plain.hasNbt() && plain.isOf(basin.getBlock().asItem()), "Plain pick from rim must give a clean basin");
        ItemStack copy = DaedalonBlockPick.pick(world, rim, world.getBlockState(rim), true);
        BlockPos highest = BlockPos.stream(src, src.up(16)).filter(p -> FountainBasinPartBlock.isOwnedBy(world.getBlockState(p), p, src))
                .map(BlockPos::toImmutable).max(java.util.Comparator.comparingInt(BlockPos::getY)).orElseThrow();
        BlockPos upper = dst.add(highest.subtract(src));
        world.setBlockState(upper, Blocks.OBSIDIAN.getDefaultState());
        test.assertFalse(place(world, dst, copy.copy()), "Upper fountain bowls were allowed through an obstruction");
        test.assertTrue(world.isAir(dst) && world.getBlockState(upper).isOf(Blocks.OBSIDIAN), "Rejected fountain left blocks behind");
        world.removeBlock(upper, false);
        test.assertTrue(place(world, dst, copy), "Copied fountain did not place");
        FountainBasinBlockEntity result = (FountainBasinBlockEntity)world.getBlockEntity(dst);
        test.assertTrue(result.plinthState() == source.plinthState() && result.bowlCount() == 2, "Lost fountain plinth or bowls");
        test.assertTrue(FountainBasinPartBlock.isOwnedBy(world.getBlockState(upper), upper, dst), "Upper helper did not follow the copied bowls");
        test.complete();
    }

    private static BlockState state(String id) {
        return Registries.BLOCK.get(new Identifier("daedalon", id)).getDefaultState();
    }

    private static boolean place(ServerWorld world, BlockPos pos, ItemStack stack) {
        return ((BlockItem)stack.getItem()).place(new AutomaticItemPlacementContext(world, pos, Direction.NORTH, stack, Direction.UP)).isAccepted();
    }
}
