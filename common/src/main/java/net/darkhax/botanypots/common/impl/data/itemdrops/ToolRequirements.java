package net.darkhax.botanypots.common.impl.data.itemdrops;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.darkhax.botanypots.common.impl.BotanyPotsMod;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;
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
 * name their type with {@code condition}) and the 26.3 format (one {@code condition} object named with {@code type})
 * are read. A condition this class can not describe is treated as no tool requirement, so nothing wrong is shown.
 */
public final class ToolRequirements {

    private static final String REQUIRES_KEY = "tooltip.botanypots.requires_tool";

    private ToolRequirements() {
    }

    /**
     * Describes the tool requirement of each display item, in the same order as the display items.
     *
     * @param server       The running server, used to encode the table.
     * @param table        The loot table the items come from.
     * @param displayItems The display items of the table.
     * @return One line per display item: the requirement, or an empty component when the item needs no tool.
     */
    public static List<Component> describe(MinecraftServer server, LootTable table, List<ItemStack> displayItems) {
        final Map<Item, Component> requirements = find(server, table);
        final List<Component> notes = new ArrayList<>(displayItems.size());
        for (ItemStack stack : displayItems) {
            notes.add(requirements.getOrDefault(stack.getItem(), Component.empty()));
        }
        return notes;
    }

    private static Map<Item, Component> find(MinecraftServer server, LootTable table) {
        final Map<Item, Set<String>> keys = new HashMap<>();
        final Map<Item, List<Component>> lines = new HashMap<>();
        final Set<Item> unrestricted = new LinkedHashSet<>();
        try {
            final JsonElement json = LootTable.DIRECT_CODEC.encodeStart(server.registryAccess().createSerializationContext(JsonOps.INSTANCE), table).getOrThrow();
            if (json instanceof JsonObject root && root.get("pools") instanceof JsonArray pools) {
                for (JsonElement poolElement : pools) {
                    if (poolElement instanceof JsonObject pool && pool.get("entries") instanceof JsonArray entries) {
                        walkEntries(entries, conditionsOf(pool), keys, lines, unrestricted);
                    }
                }
            }
        }
        catch (RuntimeException e) {
            BotanyPotsMod.LOG.debug("Could not read the tool requirements of a loot table.", e);
            return Map.of();
        }
        final Map<Item, Component> result = new HashMap<>();
        lines.forEach((item, options) -> {
            if (!unrestricted.contains(item) && !options.isEmpty()) {
                result.put(item, Component.translatable(REQUIRES_KEY, joined(options, "or")).withStyle(ChatFormatting.GOLD));
            }
        });
        return result;
    }

    private static void walkEntries(JsonArray entries, List<JsonObject> inherited, Map<Item, Set<String>> keys, Map<Item, List<Component>> lines, Set<Item> unrestricted) {
        for (JsonElement element : entries) {
            if (!(element instanceof JsonObject entry)) {
                continue;
            }
            final List<JsonObject> conditions = new ArrayList<>(inherited);
            conditions.addAll(conditionsOf(entry));
            if (entry.get("children") instanceof JsonArray children) {
                walkEntries(children, conditions, keys, lines, unrestricted);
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
            final Component requirement = describeAll(conditions);
            if (requirement == null) {
                unrestricted.add(item);
            }
            else if (keys.computeIfAbsent(item, i -> new LinkedHashSet<>()).add(requirement.getString())) {
                lines.computeIfAbsent(item, i -> new ArrayList<>()).add(requirement);
            }
        }
    }

    /** The tool requirement of a list of conditions that must all pass, or null when none of them needs a tool. */
    @Nullable
    private static Component describeAll(List<JsonObject> conditions) {
        final List<Component> parts = new ArrayList<>();
        for (JsonObject condition : conditions) {
            final Component part = describe(condition);
            if (part != null) {
                parts.add(part);
            }
        }
        return parts.isEmpty() ? null : joined(parts, "and");
    }

    @Nullable
    private static Component describe(JsonObject condition) {
        final String type = conditionType(condition);
        if (type == null) {
            return null;
        }
        switch (type) {
            case "minecraft:match_tool": {
                return condition.get("predicate") instanceof JsonObject predicate ? describeTool(predicate) : null;
            }
            case "minecraft:any_of":
            case "minecraft:alternative": {
                // Every alternative must name a tool; one that does not means the drop can happen without one.
                final List<Component> options = new ArrayList<>();
                for (JsonObject term : terms(condition)) {
                    final Component option = describe(term);
                    if (option == null) {
                        return null;
                    }
                    options.add(option);
                }
                return options.isEmpty() ? null : joined(options, "or");
            }
            case "minecraft:all_of": {
                return describeAll(terms(condition));
            }
            default:
                return null;
        }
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

    /** The conditions of a pool or entry, in either loot format. */
    private static List<JsonObject> conditionsOf(JsonObject owner) {
        final List<JsonObject> result = new ArrayList<>();
        if (owner.get("conditions") instanceof JsonArray list) {
            for (JsonElement element : list) {
                if (element instanceof JsonObject condition) {
                    result.add(condition);
                }
            }
        }
        if (owner.get("condition") instanceof JsonObject condition) {
            result.add(condition);
        }
        return result;
    }

    @Nullable
    private static String conditionType(JsonObject condition) {
        final String legacy = string(condition, "condition");
        return legacy != null ? legacy : string(condition, "type");
    }

    private static List<JsonObject> terms(JsonObject condition) {
        final List<JsonObject> result = new ArrayList<>();
        if (condition.get("terms") instanceof JsonArray list) {
            for (JsonElement element : list) {
                if (element instanceof JsonObject term) {
                    result.add(term);
                }
            }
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
