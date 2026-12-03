package net.darkhax.botanypots.common.impl.data.itemdrops;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.darkhax.bookshelf.common.api.function.CachedSupplier;
import net.darkhax.bookshelf.common.api.loot.LootPoolEntryDescriptions;
import net.darkhax.botanypots.common.api.context.BotanyPotContext;
import net.darkhax.botanypots.common.api.data.itemdrops.ItemDropProvider;
import net.darkhax.botanypots.common.api.data.itemdrops.ItemDropProviderType;
import net.darkhax.botanypots.common.impl.BotanyPotsMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class LootTableDrops implements ItemDropProvider {

    public static final Supplier<ItemDropProviderType<?>> TYPE = ItemDropProviderType.getLazy(BotanyPotsMod.id("loot_table"));
    public static final MapCodec<LootTableDrops> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.fieldOf("table_id").forGetter(LootTableDrops::getTableId)
    ).apply(instance, LootTableDrops::new));
    /**
     * Syncs the tool requirement of each display item, in the same order as the display items. An empty component
     * means the item needs no particular tool.
     */
    public static final StreamCodec<RegistryFriendlyByteBuf, List<Component>> DISPLAY_NOTES_STREAM = ComponentSerialization.STREAM_CODEC.apply(ByteBufCodecs.list());
    public static final StreamCodec<RegistryFriendlyByteBuf, LootTableDrops> STREAM = StreamCodec.of(
            (buf, val) -> {
                buf.writeIdentifier(val.tableId);
                ItemStack.OPTIONAL_LIST_STREAM_CODEC.encode(buf, val.displayItems.get());
                DISPLAY_NOTES_STREAM.encode(buf, val.getDisplayNotes());
            },
            buf -> {
                final Identifier tableId = buf.readIdentifier();
                final List<ItemStack> items = ItemStack.OPTIONAL_LIST_STREAM_CODEC.decode(buf);
                final List<Component> notes = DISPLAY_NOTES_STREAM.decode(buf);
                return new LootTableDrops(tableId, items, notes);
            }
    );

    private final Identifier tableId;
    private final CachedSupplier<LootTable> cachedTable;
    private final CachedSupplier<List<ItemStack>> displayItems;
    private final CachedSupplier<List<Component>> displayNotes;

    // Server
    public LootTableDrops(Identifier tableId) {
        this.tableId = tableId;
        this.cachedTable = CachedSupplier.cache(this::lookupTable);
        this.displayItems = CachedSupplier.cache(this::buildDisplayItems);
        this.displayNotes = CachedSupplier.cache(this::buildDisplayNotes);
    }

    // client
    public LootTableDrops(Identifier tableId, List<ItemStack> displayItems, List<Component> displayNotes) {
        this.tableId = tableId;
        this.cachedTable = CachedSupplier.singleton(null);
        this.displayItems = CachedSupplier.singleton(displayItems);
        this.displayNotes = CachedSupplier.singleton(displayNotes);
    }

    public LootTable lookupTable() {
        return BotanyPotsMod.server().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, tableId));
    }

    public List<ItemStack> buildDisplayItems() {
        return LootPoolEntryDescriptions.getUniqueItems(BotanyPotsMod.server(), this.cachedTable.get());
    }

    /**
     * Finds the tool each display item needs, such as shears or Silk Touch, from the loot table's conditions.
     */
    public List<Component> buildDisplayNotes() {
        if (!this.hasCachedTable()) {
            return List.of();
        }
        final List<Component> notes = ToolRequirements.describe(BotanyPotsMod.server(), this.cachedTable.get(), this.getDisplayItems());
        if (BotanyPotsMod.LOG.isDebugEnabled() && notes.stream().anyMatch(note -> !note.getString().isEmpty())) {
            BotanyPotsMod.LOG.debug("Tool requirements for {}: {}", this.tableId, notes.stream().map(Component::getString).toList());
        }
        return notes;
    }

    /**
     * Gets the tool requirement of each display item, in the same order as {@link #getDisplayItems()}.
     *
     * @return The requirements. An empty component means the item needs no particular tool.
     */
    public final List<Component> getDisplayNotes() {
        return this.displayNotes.get();
    }

    public final boolean hasCachedTable() {
        final LootTable table = this.cachedTable.get();
        return table != null && table != LootTable.EMPTY;
    }

    public void fallbackDrops(BotanyPotContext context, Level level, Consumer<ItemStack> drops) {
    }

    public Identifier getTableId() {
        return this.tableId;
    }

    protected LootParams getLootParams(BotanyPotContext context) {
        return context.createLootParams(null);
    }

    @Override
    public void apply(BotanyPotContext context, Level level, Consumer<ItemStack> drops) {
        if (hasCachedTable()) {
            this.cachedTable.ifPresent(table -> table.getRandomItems(this.getLootParams(context), drops));
        }
        else {
            this.fallbackDrops(context, level, drops);
        }
    }

    @Override
    public ItemDropProviderType<?> getType() {
        return TYPE.get();
    }

    @Override
    public final List<ItemStack> getDisplayItems() {
        return this.displayItems.get();
    }

    @Override
    public Optional<Component> getDisplayNote(ItemStack stack) {
        final List<ItemStack> items = this.getDisplayItems();
        final List<Component> notes = this.getDisplayNotes();
        for (int i = 0; i < items.size() && i < notes.size(); i++) {
            if (items.get(i).is(stack.getItem()) && !notes.get(i).getString().isEmpty()) {
                return Optional.of(notes.get(i));
            }
        }
        return Optional.empty();
    }
}