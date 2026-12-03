package net.darkhax.botanypots.common.impl.data.itemdrops;

import net.darkhax.botanypots.common.impl.data.BlockStateCodec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.darkhax.bookshelf.common.api.data.codecs.map.MapCodecs;
import net.darkhax.botanypots.common.api.data.itemdrops.ItemDropProviderType;
import net.darkhax.botanypots.common.impl.BotanyPotsMod;
import net.darkhax.botanypots.common.impl.Helpers;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.function.Supplier;

public class BlockStateDrops extends BlockDrops {

    public static final Supplier<ItemDropProviderType<?>> TYPE = ItemDropProviderType.getLazy(BotanyPotsMod.id("block_state"));
    public static final MapCodec<BlockStateDrops> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BlockStateCodec.HELPER.get("block_state", BlockStateDrops::getHarvestState)
    ).apply(instance, BlockStateDrops::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, BlockStateDrops> STREAM = StreamCodec.of(
            (buf, val) -> {
                Helpers.BLOCK_STATE_STREAM.encode(buf, val.getHarvestState());
                buf.writeIdentifier(val.getTableId());
                ItemStack.OPTIONAL_LIST_STREAM_CODEC.encode(buf, val.getDisplayItems());
                DISPLAY_NOTES_STREAM.encode(buf, val.getDisplayNotes());
            },
            buf -> {
                final BlockState state = Helpers.BLOCK_STATE_STREAM.decode(buf);
                final Identifier tableId = buf.readIdentifier();
                final List<ItemStack> items = ItemStack.OPTIONAL_LIST_STREAM_CODEC.decode(buf);
                final List<Component> notes = DISPLAY_NOTES_STREAM.decode(buf);
                return new BlockStateDrops(state, tableId, items, notes);
            }
    );

    // server
    public BlockStateDrops(BlockState state) {
        super(state.getBlock(), state);
    }

    // client
    public BlockStateDrops(BlockState state, Identifier tableId, List<ItemStack> displayItems, List<Component> notes) {
        super(state.getBlock(), state, tableId, displayItems, notes);
    }

    @Override
    public ItemDropProviderType<?> getType() {
        return TYPE.get();
    }
}