/*
 * This file is part of ViaVersion - https://github.com/ViaVersion/ViaVersion
 * Copyright (C) 2016-2026 ViaVersion and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.viaversion.viaversion.protocols.v26_3to26_4;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.IntArrayTag;
import com.viaversion.nbt.tag.Tag;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.data.MappingData;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.Particle;
import com.viaversion.viaversion.api.minecraft.RegistryType;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.minecraft.Vector3d;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.data.version.StructuredDataKeys26_3;
import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_4;
import com.viaversion.viaversion.api.minecraft.entitydata.types.EntityDataTypes26_3;
import com.viaversion.viaversion.api.protocol.AbstractProtocol;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.protocol.packet.State;
import com.viaversion.viaversion.api.protocol.packet.provider.PacketTypesProvider;
import com.viaversion.viaversion.api.protocol.packet.provider.SimplePacketTypesProvider;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.chunk.ChunkType26_1;
import com.viaversion.viaversion.api.type.types.misc.ParticleType;
import com.viaversion.viaversion.api.type.types.version.Types1_20_5;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.connection.ProtocolStorablesBase;
import com.viaversion.viaversion.protocols.base.ClientboundLoginPackets;
import com.viaversion.viaversion.protocols.v1_21_7to1_21_9.packet.ServerboundConfigurationPackets1_21_9;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundConfigurationPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPacket26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPacket26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ServerboundPackets26_3;
import com.viaversion.viaversion.protocols.v26_2to26_3.rewriter.RecipeDisplayRewriter26_3;
import com.viaversion.viaversion.protocols.v26_3to26_4.data.MappingData26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundConfigurationPackets26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPacket26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.rewriter.BlockItemPacketRewriter26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.rewriter.CommandRewriter26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.rewriter.EntityPacketRewriter26_4;
import com.viaversion.viaversion.protocols.v26_3to26_4.storage.ProtocolStorables26_4;
import com.viaversion.viaversion.rewriter.BlockRewriter;
import com.viaversion.viaversion.rewriter.ParticleRewriter;
import com.viaversion.viaversion.rewriter.RecipeDisplayRewriter;
import com.viaversion.viaversion.rewriter.RegistryDataRewriter;
import com.viaversion.viaversion.rewriter.TagRewriter;
import com.viaversion.viaversion.rewriter.block.BlockRewriter1_21_5;
import com.viaversion.viaversion.util.ComponentUtil;
import com.viaversion.viaversion.util.Rewritable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import static com.viaversion.viaversion.util.ProtocolUtil.packetTypeMap;

public final class Protocol26_3To26_4 extends AbstractProtocol<ClientboundPacket26_3, ClientboundPacket26_4, ServerboundPacket26_3, ServerboundPacket26_3> {

    public static final MappingData26_4 MAPPINGS = new MappingData26_4();
    // Login packet ids that changed meaning in 26.4
    private static final int APPLY_OPTIONS = 6;
    private static final int OPTIONS_APPLIED = 5;
    private static final byte COMPRESSION_OPTION = 2;
    // Level events removed in 26.4, the server plays these sounds directly now
    private static final int DISPENSER_LAUNCH = 1002;
    private static final int FIREWORK_SHOOT = 1004;
    private static final int WIND_CHARGE_SHOOT = 1051;
    private static final int BLOCKS_SOURCE = 4;
    private static final int NEUTRAL_SOURCE = 6;
    // 26.3 clients used these values for particles that now carry them as options
    private static final float CURRENT_DOWN_RADIUS = 0.6F;
    private static final float BUBBLE_COLUMN_UP_POP_CHANCE = 0F;
    private final EntityPacketRewriter26_4 entityRewriter = new EntityPacketRewriter26_4(this);
    private final BlockItemPacketRewriter26_4 itemRewriter = new BlockItemPacketRewriter26_4(this);
    private final BlockRewriter<ClientboundPacket26_3> blockRewriter = new BlockRewriter1_21_5<>(this, ChunkType26_1::new);
    private final ParticleRewriter<ClientboundPacket26_3> particleRewriter = new ParticleRewriter<>(this) {
        @Override
        public void rewriteParticle(final UserConnection connection, final Particle particle) {
            super.rewriteParticle(connection, particle);
            final String identifier = MAPPINGS.getParticleMappings().mappedIdentifier(particle.id());
            if ("minecraft:current_down".equals(identifier)) {
                particle.add(Types.FLOAT, CURRENT_DOWN_RADIUS);
            } else if ("minecraft:bubble_column_up".equals(identifier)) {
                particle.add(Types.FLOAT, BUBBLE_COLUMN_UP_POP_CHANCE);
            }
        }
    };
    private final TagRewriter<ClientboundPacket26_3> tagRewriter = new TagRewriter<>(this);
    private final RecipeDisplayRewriter<ClientboundPacket26_3> recipeRewriter = new RecipeDisplayRewriter26_3<>(this);
    private final RegistryDataRewriter registryDataRewriter = new RegistryDataRewriter(this);
    private final CommandRewriter26_4 commandRewriter = new CommandRewriter26_4(this);

    public Protocol26_3To26_4() {
        super(ClientboundPacket26_3.class, ClientboundPacket26_4.class, ServerboundPacket26_3.class, ServerboundPacket26_3.class);
    }

    @Override
    protected void registerPackets() {
        super.registerPackets();

        registerLoginPackets();

        replaceClientbound(ClientboundPackets26_3.COMMANDS, commandRewriter::handle1_19);

        registerClientbound(ClientboundPackets26_3.TRANSFER, this::handleTransfer);
        registerClientbound(ClientboundConfigurationPackets26_3.TRANSFER, this::handleTransfer);

        replaceClientbound(ClientboundPackets26_3.EXPLODE, wrapper -> {
            wrapper.passthrough(Types.DOUBLE); // X
            wrapper.passthrough(Types.DOUBLE); // Y
            wrapper.passthrough(Types.DOUBLE); // Z
            wrapper.passthrough(Types.FLOAT); // Radius
            wrapper.passthrough(Types.INT); // Block count

            // Moved into its own packet
            final Vector3d knockback = wrapper.read(Types.BOOLEAN) ? new Vector3d(wrapper.read(Types.DOUBLE), wrapper.read(Types.DOUBLE), wrapper.read(Types.DOUBLE)) : null;

            final Particle explosionParticle = wrapper.read(particleRewriter.particleType());
            particleRewriter.rewriteParticle(wrapper.user(), explosionParticle);
            final Holder<SoundEvent> sound = SoundEvent.rewriteHolder(wrapper.read(Types.SOUND_EVENT), Rewritable.soundRewriteFunction(this, true));

            final int blockParticleCount = wrapper.read(Types.VAR_INT);
            final List<BlockParticle> blockParticles = new ArrayList<>(blockParticleCount);
            for (int i = 0; i < blockParticleCount; i++) {
                final Particle particle = wrapper.read(particleRewriter.particleType());
                particleRewriter.rewriteParticle(wrapper.user(), particle);
                blockParticles.add(new BlockParticle(particle, wrapper.read(Types.FLOAT), wrapper.read(Types.FLOAT), wrapper.read(Types.VAR_INT)));
            }
            final boolean playSound = wrapper.read(Types.BOOLEAN);

            wrapper.write(Types.BOOLEAN, true);
            wrapper.write(particleRewriter.mappedParticleType(), explosionParticle);
            wrapper.write(Types.OPTIONAL_SOUND_EVENT, playSound ? sound : null);
            wrapper.write(Types.VAR_INT, blockParticleCount);
            for (final BlockParticle blockParticle : blockParticles) {
                wrapper.write(particleRewriter.mappedParticleType(), blockParticle.particle());
                wrapper.write(Types.FLOAT, blockParticle.scaling());
                wrapper.write(Types.FLOAT, blockParticle.speed());
                wrapper.write(Types.VAR_INT, blockParticle.weight());
            }

            if (knockback != null) {
                entityRewriter.sendExplosionKnockback(wrapper, knockback);
            }
        });

        appendClientbound(ClientboundPackets26_3.LEVEL_EVENT, wrapper -> {
            final int id = wrapper.get(Types.INT, 0);
            final BlockPosition position = wrapper.get(Types.BLOCK_POSITION1_14, 0);
            final ThreadLocalRandom random = ThreadLocalRandom.current();
            switch (id) {
                case DISPENSER_LAUNCH -> sendSound(wrapper, "block.dispenser.launch", BLOCKS_SOURCE, position, 1F, 1.2F);
                case FIREWORK_SHOOT -> sendSound(wrapper, "entity.firework_rocket.shoot", NEUTRAL_SOURCE, position, 1F, 1.2F);
                case WIND_CHARGE_SHOOT -> sendSound(wrapper, "entity.wind_charge.throw", BLOCKS_SOURCE, position, 0.5F, 0.4F / (random.nextFloat() * 0.4F + 0.8F));
                default -> {
                    return;
                }
            }
            wrapper.cancel();
        });
    }

    private void registerLoginPackets() {
        // 26.4 replaced the RSA key exchange, the new one can't be answered on behalf of either side
        registerClientbound(State.LOGIN, ClientboundLoginPackets.HELLO.getId(), ClientboundLoginPackets.LOGIN_DISCONNECT.getId(), wrapper -> {
            wrapper.read(Types.STRING); // Server ID
            wrapper.read(Types.BYTE_ARRAY_PRIMITIVE); // Public key
            wrapper.read(Types.BYTE_ARRAY_PRIMITIVE); // Challenge
            wrapper.read(Types.BOOLEAN); // Authenticate
            wrapper.write(Types.COMPONENT, ComponentUtil.plainToJson("This server requires encryption, which ViaVersion cannot translate for 26.4 clients."));
        });

        // Compression is now only applied once the server tells the client to, so apply it right away.
        // Both packets have to be handled before the next one is decoded, which is already compressed.
        registerClientbound(State.LOGIN, ClientboundLoginPackets.LOGIN_COMPRESSION, wrapper -> {
            wrapper.passthrough(Types.VAR_INT); // Threshold
            wrapper.send(Protocol26_3To26_4.class);
            wrapper.cancel();

            final PacketWrapper applyOptions = wrapper.create(APPLY_OPTIONS);
            applyOptions.write(Types.BYTE, COMPRESSION_OPTION);
            applyOptions.send(Protocol26_3To26_4.class);
        });
        cancelServerbound(State.LOGIN, OPTIONS_APPLIED);

        registerClientbound(State.LOGIN, ClientboundLoginPackets.LOGIN_FINISHED, wrapper -> {
            wrapper.passthrough(Types.UUID); // UUID
            wrapper.passthrough(Types.STRING); // Name
            wrapper.passthrough(Types.PROFILE_PROPERTY_ARRAY);
            wrapper.passthrough(Types.UUID); // Session ID
            wrapper.write(Types.BYTE, (byte) 0); // Options, compression has already been applied
        });
    }

    private void handleTransfer(final PacketWrapper wrapper) {
        wrapper.passthrough(Types.STRING); // Host
        wrapper.passthrough(Types.VAR_INT); // Port
        wrapper.write(Types.VAR_INT, 0); // Properties
    }

    private void sendSound(final PacketWrapper wrapper, final String sound, final int source, final BlockPosition position, final float volume, final float pitch) {
        final PacketWrapper soundPacket = wrapper.create(ClientboundPackets26_4.SOUND);
        soundPacket.write(Types.VAR_INT, MAPPINGS.getFullSoundMappings().mappedId(sound) + 1);
        soundPacket.write(Types.VAR_INT, source);
        soundPacket.write(Types.INT, position.x() * 8 + 4); // Block center
        soundPacket.write(Types.INT, position.y() * 8 + 4);
        soundPacket.write(Types.INT, position.z() * 8 + 4);
        soundPacket.write(Types.FLOAT, volume);
        soundPacket.write(Types.FLOAT, pitch);
        soundPacket.write(Types.LONG, ThreadLocalRandom.current().nextLong()); // Seed
        soundPacket.send(Protocol26_3To26_4.class);
    }

    @Override
    protected void onMappingDataLoaded() {
        EntityTypes26_4.initialize(this);
        ParticleType.Fillers.fill26_4(this);
        mappedTypes().structuredData.filler(this).add(StructuredDataKey.CUSTOM_DATA, StructuredDataKey.MAX_STACK_SIZE, StructuredDataKey.MAX_DAMAGE,
            StructuredDataKey.UNBREAKABLE1_21_5, StructuredDataKey.RARITY, StructuredDataKey.TOOLTIP_DISPLAY26_4, StructuredDataKey.DAMAGE_RESISTANT26_1,
            StructuredDataKey.CUSTOM_NAME, StructuredDataKey.LORE, StructuredDataKey.ENCHANTMENTS1_21_5,
            StructuredDataKey.CUSTOM_MODEL_DATA1_21_4, StructuredDataKey.BLOCKS_ATTACKS26_1, StructuredDataKey.PROVIDES_BANNER_PATTERNS26_1,
            StructuredDataKey.REPAIR_COST, StructuredDataKey.CREATIVE_SLOT_LOCK, StructuredDataKey.ENCHANTMENT_GLINT_OVERRIDE,
            StructuredDataKey.INTANGIBLE_PROJECTILE, StructuredDataKey.STORED_ENCHANTMENTS1_21_5, StructuredDataKey.DYED_COLOR1_21_5,
            StructuredDataKey.MAP_ID, StructuredDataKey.MAP_DECORATIONS, StructuredDataKey.MAP_POST_PROCESSING,
            StructuredDataKey.POTION_CONTENTS1_21_2, StructuredDataKey.SUSPICIOUS_STEW_EFFECTS, StructuredDataKey.WRITABLE_BOOK_CONTENT,
            StructuredDataKey.WRITTEN_BOOK_CONTENT, StructuredDataKey.TRIM26_3, StructuredDataKey.DEBUG_STICK_STATE, StructuredDataKey.ENTITY_DATA1_21_9,
            StructuredDataKey.BUCKET_ENTITY_DATA, StructuredDataKey.BLOCK_ENTITY_DATA1_21_9, StructuredDataKey.INSTRUMENT26_3,
            StructuredDataKey.RECIPES, StructuredDataKey.LODESTONE_TRACKER, StructuredDataKey.FIREWORK_EXPLOSION, StructuredDataKey.FIREWORKS,
            StructuredDataKey.PROFILE1_21_9, StructuredDataKey.NOTE_BLOCK_SOUND, StructuredDataKey.BANNER_PATTERNS, StructuredDataKey.BASE_COLOR,
            StructuredDataKey.BLOCK_STATE, StructuredDataKey.BEES1_21_9, StructuredDataKey.LOCK1_21_2,
            StructuredDataKey.CONTAINER_LOOT, StructuredDataKey.TOOL1_21_5, StructuredDataKey.ITEM_NAME, StructuredDataKey.OMINOUS_BOTTLE_AMPLIFIER,
            StructuredDataKey.FOOD1_21_2, StructuredDataKey.JUKEBOX_PLAYABLE26_1, StructuredDataKey.ATTRIBUTE_MODIFIERS1_21_6,
            StructuredDataKey.REPAIRABLE, StructuredDataKey.ENCHANTABLE, StructuredDataKey.CONSUMABLE26_4, StructuredDataKey.ATTACK_RANGE,
            StructuredDataKey.USE_COOLDOWN, StructuredDataKey.DAMAGE, StructuredDataKey.EQUIPPABLE26_4, StructuredDataKey.ITEM_MODEL,
            StructuredDataKey.GLIDER, StructuredDataKey.TOOLTIP_STYLE, StructuredDataKey.DEATH_PROTECTION26_3, StructuredDataKey.WEAPON,
            StructuredDataKey.POTION_DURATION_SCALE, StructuredDataKey.VILLAGER_VARIANT, StructuredDataKey.WOLF_VARIANT, StructuredDataKey.WOLF_COLLAR,
            StructuredDataKey.FOX_VARIANT, StructuredDataKey.SALMON_SIZE, StructuredDataKey.PARROT_VARIANT, StructuredDataKey.TROPICAL_FISH_PATTERN,
            StructuredDataKey.TROPICAL_FISH_BASE_COLOR, StructuredDataKey.TROPICAL_FISH_PATTERN_COLOR, StructuredDataKey.MOOSHROOM_VARIANT,
            StructuredDataKey.RABBIT_VARIANT, StructuredDataKey.PIG_VARIANT, StructuredDataKey.FROG_VARIANT, StructuredDataKey.HORSE_VARIANT,
            StructuredDataKey.PAINTING_VARIANT, StructuredDataKey.LLAMA_VARIANT, StructuredDataKey.AXOLOTL_VARIANT, StructuredDataKey.CAT_VARIANT,
            StructuredDataKey.CAT_COLLAR, StructuredDataKey.SHEEP_COLOR, StructuredDataKey.SHULKER_COLOR, StructuredDataKey.PROVIDES_TRIM_MATERIAL26_3,
            StructuredDataKey.BREAK_SOUND, StructuredDataKey.COW_VARIANT, StructuredDataKey.CHICKEN_VARIANT26_1, StructuredDataKey.WOLF_SOUND_VARIANT,
            StructuredDataKey.USE_EFFECTS, StructuredDataKey.MINIMUM_ATTACK_CHARGE, StructuredDataKey.DAMAGE_TYPE26_1, StructuredDataKey.PIERCING_WEAPON,
            StructuredDataKey.KINETIC_WEAPON, StructuredDataKey.ZOMBIE_NAUTILUS_VARIANT26_1, StructuredDataKey.ADDITIONAL_TRADE_COST,
            StructuredDataKey.DYE, StructuredDataKey.PIG_SOUND_VARIANT, StructuredDataKey.COW_SOUND_VARIANT, StructuredDataKey.CHICKEN_SOUND_VARIANT, StructuredDataKey.CAT_SOUND_VARIANT,
            StructuredDataKey.PROVIDES_POTTERY_PATTERN, StructuredDataKey.BLOCK_TRANSFORMER, StructuredDataKey.COMPOSTABLE, StructuredDataKey.VILLAGER_FOOD,
            StructuredDataKey.DISPENSE_BEHAVIOR, StructuredDataKey.COOKING_FUEL, StructuredDataKey.BREWING_FUEL, StructuredDataKey.MOB_VISIBILITY,
            StructuredDataKey.SIGN_TEXT_BACK, StructuredDataKey.SIGN_TEXT_FRONT, StructuredDataKey.WAXED, StructuredDataKey.CUSHION_COLOR,
            StructuredDataKey.ATTACK_ANIMATION, StructuredDataKey.INTERACT_ANIMATION);

        // 26.4 clients fail to load items without the dispense behaviors, and blocks fall back to empty sounds without the sound sets
        registryDataRewriter.addEntries("block_sound_set", registryDataRewriter.entriesFromTag(MAPPINGS.blockSoundSetRegistry()));
        registryDataRewriter.addEntries("dispense_behavior", registryDataRewriter.entriesFromTag(MAPPINGS.dispenseBehaviorRegistry()));
        // 26.4 clients fail to load registries when built-in data refers to entries 26.3 servers do not send
        for (final Map.Entry<String, Tag> registry : MAPPINGS.registryAdditions().entrySet()) {
            registryDataRewriter.addEntries(registry.getKey(), registryDataRewriter.entriesFromTag((CompoundTag) registry.getValue()));
        }

        // Keep the server's contents for tags that only changed their name. Regeneration immunity was split out of
        // ignores_poison_and_regen, so it gets the vanilla contents with the other new tags.
        tagRewriter.renameTag(RegistryType.ENTITY, "freeze_immune_entity_types", "immune_to_freezing");
        tagRewriter.renameTag(RegistryType.ENTITY, "ignores_poison_and_regen", "immune_to_poison");
        for (final Map.Entry<String, Tag> registry : MAPPINGS.tagAdditions().entrySet()) {
            final RegistryType type = RegistryType.getByKey(registry.getKey());
            for (final Map.Entry<String, Tag> tag : ((CompoundTag) registry.getValue()).entrySet()) {
                tagRewriter.addTagRaw(type, tag.getKey(), ((IntArrayTag) tag.getValue()).getValue().clone());
            }
        }

        super.onMappingDataLoaded();
    }

    @Override
    public ProtocolStorablesBase createStorables() {
        return new ProtocolStorables26_4();
    }

    @Override
    public void init(final UserConnection connection) {
        addEntityTracker(connection);
        addItemHasher(connection);
    }

    @Override
    public MappingData getMappingData() {
        return MAPPINGS;
    }

    @Override
    public EntityPacketRewriter26_4 getEntityRewriter() {
        return entityRewriter;
    }

    @Override
    public BlockItemPacketRewriter26_4 getItemRewriter() {
        return itemRewriter;
    }

    @Override
    public BlockRewriter<ClientboundPacket26_3> getBlockRewriter() {
        return blockRewriter;
    }

    @Override
    public RegistryDataRewriter getRegistryDataRewriter() {
        return registryDataRewriter;
    }

    @Override
    public RecipeDisplayRewriter<ClientboundPacket26_3> getRecipeRewriter() {
        return recipeRewriter;
    }

    @Override
    public ParticleRewriter<ClientboundPacket26_3> getParticleRewriter() {
        return particleRewriter;
    }

    @Override
    public TagRewriter<ClientboundPacket26_3> getTagRewriter() {
        return tagRewriter;
    }

    @Override
    public Types1_20_5<StructuredDataKeys26_3, EntityDataTypes26_3> types() {
        return VersionedTypes.V26_3;
    }

    @Override
    public Types1_20_5<StructuredDataKeys26_3, EntityDataTypes26_3> mappedTypes() {
        return VersionedTypes.V26_4;
    }

    @Override
    protected PacketTypesProvider<ClientboundPacket26_3, ClientboundPacket26_4, ServerboundPacket26_3, ServerboundPacket26_3> createPacketTypesProvider() {
        return new SimplePacketTypesProvider<>(
            packetTypeMap(unmappedClientboundPacketType, ClientboundPackets26_3.class, ClientboundConfigurationPackets26_3.class),
            packetTypeMap(mappedClientboundPacketType, ClientboundPackets26_4.class, ClientboundConfigurationPackets26_4.class),
            packetTypeMap(mappedServerboundPacketType, ServerboundPackets26_3.class, ServerboundConfigurationPackets1_21_9.class),
            packetTypeMap(unmappedServerboundPacketType, ServerboundPackets26_3.class, ServerboundConfigurationPackets1_21_9.class)
        );
    }

    private record BlockParticle(Particle particle, float scaling, float speed, int weight) {
    }
}
