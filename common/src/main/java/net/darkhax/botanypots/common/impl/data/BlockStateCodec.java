package net.darkhax.botanypots.common.impl.data;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import net.darkhax.bookshelf.common.api.data.codecs.map.MapCodecHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Reads and writes block states as {@code {"block": "minecraft:wheat", "properties": {"age": "7"}}}.
 * <p>
 * Botany Pots data, and every datapack written for it, uses this format. Bookshelf 26.3 replaced its codec of this
 * shape with vanilla's {@code BlockState.FULL_CODEC}, which expects {@code id} instead of {@code block}. Keeping a copy
 * here means the same data loads on 26.1.2 and 26.3. Adapted from Bookshelf's {@code MapCodecs} by Darkhax (LGPL 2.1).
 */
public final class BlockStateCodec {

    public static final MapCodec<BlockState> MAP_CODEC = Codec.mapPair(
            BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block"),
            Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("properties")
    ).flatXmap(BlockStateCodec::decode, BlockStateCodec::encode);

    public static final MapCodecHelper<BlockState> HELPER = new MapCodecHelper<>(MAP_CODEC.codec());

    private BlockStateCodec() {
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static DataResult<BlockState> decode(Pair<Block, Optional<Map<String, String>>> props) {
        final Block block = props.getFirst();
        final Map<String, String> properties = props.getSecond().orElse(Map.of());
        BlockState state = block.defaultBlockState();
        if (properties.isEmpty()) {
            return DataResult.success(state);
        }
        final StateDefinition<Block, BlockState> definition = block.getStateDefinition();
        for (Map.Entry<String, String> entry : properties.entrySet()) {
            final Property<?> property = definition.getProperty(entry.getKey());
            if (property == null) {
                return DataResult.error(() -> "The property \"" + entry.getKey() + "\" is not valid for block \"" + BuiltInRegistries.BLOCK.getKey(block) + "\". Available properties: " + definition.getProperties().stream().map(Property::getName).collect(Collectors.joining(", ")));
            }
            final Optional<?> value = property.getValue(entry.getValue());
            if (value.isEmpty()) {
                return DataResult.error(() -> "\"" + entry.getValue() + "\" is not a valid value for property \"" + property.getName() + "\" on block \"" + BuiltInRegistries.BLOCK.getKey(block) + "\".");
            }
            try {
                state = state.setValue((Property) property, (Comparable) value.get());
            }
            catch (Exception e) {
                return DataResult.error(e::getMessage);
            }
        }
        return DataResult.success(state);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static DataResult<Pair<Block, Optional<Map<String, String>>>> encode(BlockState state) {
        final Map<String, String> properties = new HashMap<>();
        for (Property property : state.getProperties()) {
            properties.put(property.getName(), property.getName(state.getValue(property)));
        }
        return DataResult.success(Pair.of(state.getBlock(), properties.isEmpty() ? Optional.empty() : Optional.of(properties)));
    }
}
