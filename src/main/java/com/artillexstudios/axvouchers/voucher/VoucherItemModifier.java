package com.artillexstudios.axvouchers.voucher;

import com.artillexstudios.axapi.items.PacketItemModifier;
import com.artillexstudios.axapi.items.PacketItemModifierListener;
import com.artillexstudios.axapi.items.WrappedItemStack;
import com.artillexstudios.axapi.items.component.type.ProfileProperties;
import com.artillexstudios.axapi.items.components.DataComponents;
import com.artillexstudios.axapi.items.components.data.ItemLore;
import com.artillexstudios.axapi.items.nbt.CompoundTag;
import com.artillexstudios.axapi.utils.GameProfile;
import com.artillexstudios.axapi.utils.Pair;
import com.artillexstudios.axapi.utils.PlayerSkin;
import com.artillexstudios.axapi.utils.ResolvableProfile;
import com.artillexstudios.axapi.utils.StringUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

public class VoucherItemModifier implements PacketItemModifierListener {
    private static final UUID NIL_UUID = new UUID(0, 0);

    @Override
    public void modifyItemStack(Player player, WrappedItemStack stack, PacketItemModifier.Context context) {
        CompoundTag tag = stack.get(DataComponents.CUSTOM_DATA);
        if (!tag.contains("axvouchers-id")) {
            return;
        }

        Voucher voucher = Vouchers.parse(tag.getString("axvouchers-id"));
        if (voucher == null) {
            return;
        }

        String rawPlaceholders = Vouchers.placeholderString(tag);
        Pair<String, String>[] cachedPlaceholders = voucher.placeholderCache().computeIfAbsent(rawPlaceholders, Vouchers::placeholders);
        if (context == PacketItemModifier.Context.EQUIPMENT || context == PacketItemModifier.Context.DROPPED_ITEM) {
            String type = voucher.getMaterial();
            for (Pair<String, String> placeholder : cachedPlaceholders) {
                type = type.replace(placeholder.first(), placeholder.getValue());
            }

            Material material = Material.matchMaterial(type.toUpperCase(Locale.ENGLISH));
            stack.set(DataComponents.MATERIAL, material == null ? Material.STICK : material);

            if (voucher.getTexture() != null && material == Material.PLAYER_HEAD) {
                ProfileProperties properties = new ProfileProperties(NIL_UUID, "axvouchers");
                properties.put("textures", new ProfileProperties.Property("textures", voucher.getTexture(), null));
                stack.set(DataComponents.PROFILE, new ResolvableProfile(new GameProfile("axapi", NIL_UUID, properties), new PlayerSkin.Patch(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty())));
            }
            return;
        }

        byte[] serialized = stack.serialize();
        tag.putByteArray("axvouchers-previous-state", serialized);
        stack.set(DataComponents.CUSTOM_DATA, tag);

        List<Component> lore = stack.get(DataComponents.LORE).lines();

        if (lore.isEmpty()) {
            // We can just insert our lore
            if (!voucher.getLore().isEmpty()) {
                stack.set(DataComponents.LORE, ItemLore.create(new ArrayList<>(voucher.loreCache().computeIfAbsent(rawPlaceholders, string -> {
                    TagResolver[] placeholders = new TagResolver[0];
                    if (!voucher.placeholders().isEmpty()) {
                        placeholders = Vouchers.tagResolvers(string);
                    }

                    return StringUtils.formatList(voucher.getLore(), placeholders);
                })), List.of()));
            }
        } else {
            // The item already has some lore. I guess we want to put it at the end maybe?
            List<Component> newLore = new ArrayList<>(voucher.loreCache().computeIfAbsent(rawPlaceholders, string -> {
                TagResolver[] placeholders = new TagResolver[0];
                if (!voucher.placeholders().isEmpty()) {
                    placeholders = Vouchers.tagResolvers(string);
                }
                return StringUtils.formatList(voucher.getLore(), placeholders);
            }));

            newLore.addAll(lore);

            if (voucher.getLore() != null && !voucher.getLore().isEmpty()) {
                stack.set(DataComponents.LORE, ItemLore.create(newLore));
            }
        }

        if (voucher.getName() != null && !voucher.getName().isBlank()) {
            stack.set(DataComponents.CUSTOM_NAME, voucher.nameCache().computeIfAbsent(rawPlaceholders, string -> {
                TagResolver[] placeholders = new TagResolver[0];
                if (!voucher.placeholders().isEmpty()) {
                    placeholders = Vouchers.tagResolvers(string);
                }

                return StringUtils.format(voucher.getName(), placeholders);
            }));
        }

        String type = voucher.getMaterial();
        for (Pair<String, String> placeholder : cachedPlaceholders) {
            type = type.replace(placeholder.first(), placeholder.getValue());
        }

        Material material = Material.matchMaterial(type.toUpperCase(Locale.ENGLISH));
        stack.set(DataComponents.MATERIAL, material == null ? Material.STICK : material);
        if (voucher.getTexture() != null && material == Material.PLAYER_HEAD) {
            ProfileProperties properties = new ProfileProperties(NIL_UUID, "axvouchers");
            properties.put("textures", new ProfileProperties.Property("textures", voucher.getTexture(), null));
            stack.set(DataComponents.PROFILE, new ResolvableProfile(new GameProfile("axapi", NIL_UUID, properties), new PlayerSkin.Patch(Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty())));
        }
    }

    @Override
    public void restore(WrappedItemStack stack) {
        CompoundTag tag = stack.get(DataComponents.CUSTOM_DATA);
        if (!tag.contains("axvouchers-id")) {
            return;
        }

        Voucher voucher = Vouchers.parse(tag.getString("axvouchers-id"));
        if (voucher == null) {
            return;
        }

        byte[] previous = tag.getByteArray("axvouchers-previous-state");
        if (previous.length == 0) {
            return;
        }

        WrappedItemStack wrapped = WrappedItemStack.wrap(previous);
        ItemLore lore = wrapped.get(DataComponents.LORE);
        stack.set(DataComponents.LORE, lore);
        stack.set(DataComponents.CUSTOM_NAME, null);
        tag.remove("axvouchers-previous-state");
        stack.set(DataComponents.CUSTOM_DATA, tag);
    }
}
