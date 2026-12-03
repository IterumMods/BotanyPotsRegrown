package net.darkhax.botanypots.common.impl.data.itemdrops;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.DynamicOps;
import com.mojang.serialization.JsonOps;
import net.darkhax.botanypots.common.impl.BotanyPotsMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Finds the harvest tool each item of a loot table needs, such as shears or Silk Touch, so recipe viewers can show it.
 * <p>
 * The table is encoded back to JSON and its {@code match_tool} conditions are read from there, so this works without
 * access to the private fields of loot pools. Both the 26.1 condition format ({@code conditions} lists whose entries
 * name their type with {@code condition}) and the 26.3 format (one {@code condition} named with {@code type}) are read.
 * A condition can also refer to a named predicate from the predicate registry, either as a bare id (how 26.3 writes
 * {@code minecraft:tool/can_silk_touch}) or as a {@code minecraft:reference} condition; those are looked up and read in
 * turn. A condition this class can not describe is treated as no tool requirement, so nothing wrong is shown.
 */
public final class ToolRequirements {

    private static final String REQUIRES_KEY = "tooltip.botanypots.requires_tool";
    private static final int MAX_REFERENCE_DEPTH = 8;

    private final MinecraftServer server;
    private final DynamicOps<JsonElement> ops;
    private final Map<Item, Set<String>> keys = new HashMap<>();
    private final Map<Item, List<Component>> lines = new HashMap<>();
    private final Set<Item> unrestricted = new LinkedHashSet<>();

    private ToolRequirements(MinecraftServer server) {
        this.server = server;
        this.ops = server.registryAccess().createSerializationContext(JsonOps.INSTANCE);
    }

    /**
     * Describes the tool requirement of each display item, in the same order as the display items.
     *
     * @param server       The running server, used to encode the table and look up named predicates.
     * @param table        The loot table the items come from.
     * @param displayItems The display items of the table.
     * @return One line per display item: the requirement, or an empty component when the item needs no tool.
     */
    public static List<Component> describe(MinecraftServer server, LootTable table, List<ItemStack> displayItems) {
        final Map<Item, Component> requirements = new ToolRequirements(server).find(table);
        final List<Component> notes = new ArrayList<>(displayItems.size());
        for (ItemStack stack : displayItems) {
            notes.add(requirements.getOrDefault(stack.getItem(), Component.empty()));
        }
        return notes;
    }

    private Map<Item, Component> find(LootTable table) {
        try {
            final JsonElement json = LootTable.DIRECT_CODEC.encodeStart(this.ops, table).getOrThrow();
            if (json instanceof JsonObject root && root.get("pools") instanceof JsonArray pools) {
                for (JsonElement poolElement : pools) {
                    if (poolElement instanceof JsonObject pool && pool.get("entries") instanceof JsonArray entries) {
                        this.walkEntries(entries, conditionsOf(pool));
                    }
                }
            }
        }
        catch (RuntimeException e) {
            BotanyPotsMod.LOG.debug("Could not read the tool requirements of a loot table.", e);
            return Map.of();
        }
        final Map<Item, Component> result = new HashMap<>();
        this.lines.forEach((item, options) -> {
            if (!this.unrestricted.contains(item) && !options.isEmpty()) {
                result.put(item, Component.translatable(REQUIRES_KEY, joined(options, "or")).withStyle(ChatFormatting.GOLD));
            }
        });
        return result;
    }

    private void walkEntries(JsonArray entries, List<JsonElement> inherited) {
        for (JsonElement element : entries) {
            if (!(element instanceof JsonObject entry)) {
                continue;
            }
            final List<JsonElement> conditions = new ArrayList<>(inherited);
            conditions.addAll(conditionsOf(entry));
            if (entry.get("children") instanceof JsonArray children) {
                this.walkEntries(children, conditions);
                continue;
            }
            if (!"minecraft:item".equals(string(entry, "type")) || string(entry, "name") == null) {
                continue;
            }
            final Identifier itemId = Identifier.tryParse(string(entry, "name"));
            if (itemId == null || !BuiltInRegistries.ITEM.containsKey(itemId)) {
                continue;
            }
            final Item item = BuiltInRegistries.ITEM.getValue(itemId);
            final Component requirement = this.describeAll(conditions, 0);
            if (requirement == null) {
                this.unrestricted.add(item);
            }
            else if (this.keys.computeIfAbsent(item, i -> new LinkedHashSet<>()).add(requirement.getString())) {
                this.lines.computeIfAbsent(item, i -> new ArrayList<>()).add(requirement);
            }
        }
    }

    /** The tool requirement of a list of conditions that must all pass, or null when none of them needs a tool. */
    @Nullable
    private Component describeAll(List<JsonElement> conditions, int depth) {
        final List<Component> parts = new ArrayList<>();
        for (JsonElement condition : conditions) {
            final Component part = this.describe(condition, depth);
            if (part != null) {
                parts.add(part);
            }
        }
        return parts.isEmpty() ? null : joined(parts, "and");
    }

    @Nullable
    private Component describe(JsonElement element, int depth) {
        final JsonObject condition = this.resolve(element, depth);
        if (condition == null) {
            return null;
        }
        final String type = conditionType(condition);
        if (type == null) {
            return null;
        }
        switch (type) {
            case "minecraft:match_tool": {
                return condition.get("predicate") instanceof JsonObject predicate ? describeTool(predicate) : null;
            }
            case "minecraft:reference": {
                return condition.get("name") != null ? this.describe(condition.get("name"), depth + 1) : null;
            }
            case "minecraft:any_of":
            case "minecraft:alternative": {
                // Every alternative must name a tool; one that does not means the drop can happen without one.
                final List<Component> options = new ArrayList<>();
                for (JsonElement term : terms(condition)) {
                    final Component option = this.describe(term, depth);
                    if (option == null) {
                        return null;
                    }
                    options.add(option);
                }
                return options.isEmpty() ? null : joined(options, "or");
            }
            case "minecraft:all_of": {
                return this.describeAll(terms(condition), depth);
            }
            default:
                return null;
        }
    }

    /**
     * Turns a condition into a JSON object. A bare id names a predicate in the predicate registry, which is looked up
     * and encoded.
     */
    @Nullable
    private JsonObject resolve(JsonElement element, int depth) {
        if (element instanceof JsonObject object) {
            return object;
        }
        if (depth >= MAX_REFERENCE_DEPTH || element == null || !element.isJsonPrimitive()) {
            return null;
        }
        final Identifier id = Identifier.tryParse(element.getAsString());
        if (id == null) {
            return null;
        }
        // 26.3 loads predicates with the other data registries; 26.1 keeps them with the reloadable loot registries.
        final ResourceKey<LootItemCondition> key = ResourceKey.create(Registries.PREDICATE, id);
        final JsonObject found = this.encodePredicate(this.server.registryAccess(), key);
        return found != null ? found : this.encodePredicate(this.server.reloadableRegistries().lookup(), key);
    }

    @Nullable
    private JsonObject encodePredicate(HolderLookup.Provider lookup, ResourceKey<LootItemCondition> key) {
        return lookup.lookup(Registries.PREDICATE)
                .flatMap(registry -> registry.get(key))
                .flatMap(holder -> LootItemCondition.DIRECT_CODEC.encodeStart(this.ops, holder.value()).result())
                .filter(JsonElement::isJsonObject)
                .map(JsonElement::getAsJsonObject)
                .orElse(null);
    }

    @Nullable
    private static Component describeTool(JsonObject predicate) {
        final List<Component> items = new ArrayList<>();
        final JsonElement itemsElement = predicate.get("items");
        if (itemsElement != null) {
            for (String id : strings(itemsElement)) {
                if (id.startsWith("#")) {
                    items.add(Component.literal(id));
                }
                else {
                    final Identifier itemId = Identifier.tryParse(id);
                    if (itemId != null && BuiltInRegistries.ITEM.containsKey(itemId)) {
                        items.add(new ItemStack(BuiltInRegistries.ITEM.getValue(itemId)).getHoverName());
                    }
                }
            }
        }
        final List<Component> enchantments = new ArrayList<>();
        if (predicate.get("predicates") instanceof JsonObject subPredicates) {
            for (String key : List.of("minecraft:enchantments", "minecraft:stored_enchantments")) {
                if (subPredicates.get(key) instanceof JsonArray list) {
                    for (JsonElement element : list) {
                        if (element instanceof JsonObject enchantment && enchantment.has("enchantments")) {
                            for (String id : strings(enchantment.get("enchantments"))) {
                                enchantments.add(enchantmentName(id));
                            }
                        }
                    }
                }
            }
        }
        if (items.isEmpty() && enchantments.isEmpty()) {
            return null;
        }
        if (items.isEmpty()) {
            return joined(enchantments, "or");
        }
        if (enchantments.isEmpty()) {
            return joined(items, "or");
        }
        return Component.translatable("tooltip.botanypots.requires_tool.with", joined(items, "or"), joined(enchantments, "or"));
    }

    private static Component enchantmentName(String id) {
        if (id.startsWith("#")) {
            return Component.literal(id);
        }
        final Identifier enchantmentId = Identifier.tryParse(id);
        return enchantmentId != null ? Component.translatable(Util.makeDescriptionId("enchantment", enchantmentId)) : Component.literal(id);
    }

    private static Component joined(List<Component> parts, String conjunction) {
        if (parts.size() == 1) {
            return parts.getFirst();
        }
        final MutableComponent result = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                result.append(Component.translatable("tooltip.botanypots.requires_tool." + conjunction));
            }
            result.append(parts.get(i));
        }
        return result;
    }

    /** The conditions of a pool or entry, in either loot format. Each is an object or a predicate id. */
    private static List<JsonElement> conditionsOf(JsonObject owner) {
        final List<JsonElement> result = new ArrayList<>();
        if (owner.get("conditions") instanceof JsonArray list) {
            list.forEach(result::add);
        }
        final JsonElement single = owner.get("condition");
        if (single != null && (single.isJsonObject() || single.isJsonPrimitive())) {
            result.add(single);
        }
        return result;
    }

    @Nullable
    private static String conditionType(JsonObject condition) {
        final String legacy = string(condition, "condition");
        return legacy != null ? legacy : string(condition, "type");
    }

    private static List<JsonElement> terms(JsonObject condition) {
        final List<JsonElement> result = new ArrayList<>();
        if (condition.get("terms") instanceof JsonArray list) {
            list.forEach(result::add);
        }
        return result;
    }

    private static List<String> strings(JsonElement element) {
        final List<String> result = new ArrayList<>();
        if (element.isJsonPrimitive()) {
            result.add(element.getAsString());
        }
        else if (element instanceof JsonArray list) {
            for (JsonElement value : list) {
                if (value.isJsonPrimitive()) {
                    result.add(value.getAsString());
                }
            }
        }
        return result;
    }

    @Nullable
    private static String string(JsonObject object, String key) {
        final JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : null;
    }
}
