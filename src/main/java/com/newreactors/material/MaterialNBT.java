package com.newreactors.material;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.newreactors.sim.material.MaterialData;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Données matière (pureté, enrichissement, burnup…) portées par les objets et les fluides.
 * 1.21.1 : composant de données {@code newreactors:material} (remplace le NBT « NRMaterial » de la 1.10.2).
 */
public final class MaterialNBT {

    /** Valeur du composant : record (equals/hashCode requis pour comparer les piles). */
    public record Tag(double purity, double enrichment, double burnup, double radioactivity, double temperature, double pressure) {
        public static final Codec<Tag> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.DOUBLE.fieldOf("purity").forGetter(Tag::purity),
                Codec.DOUBLE.fieldOf("enrichment").forGetter(Tag::enrichment),
                Codec.DOUBLE.fieldOf("burnup").forGetter(Tag::burnup),
                Codec.DOUBLE.fieldOf("radioactivity").forGetter(Tag::radioactivity),
                Codec.DOUBLE.fieldOf("temperature").forGetter(Tag::temperature),
                Codec.DOUBLE.fieldOf("pressure").forGetter(Tag::pressure)).apply(i, Tag::new));
        public static final StreamCodec<ByteBuf, Tag> STREAM = StreamCodec.composite(
                ByteBufCodecs.DOUBLE, Tag::purity, ByteBufCodecs.DOUBLE, Tag::enrichment,
                ByteBufCodecs.DOUBLE, Tag::burnup, ByteBufCodecs.DOUBLE, Tag::radioactivity,
                ByteBufCodecs.DOUBLE, Tag::temperature, ByteBufCodecs.DOUBLE, Tag::pressure, Tag::new);

        public static Tag of(MaterialData m) {
            return new Tag(m.getPurity(), m.getEnrichment(), m.getBurnup(), m.getRadioactivity(), m.getTemperature(), m.getPressure());
        }

        public MaterialData data() {
            return new MaterialData(purity, enrichment, burnup, radioactivity, temperature, pressure);
        }
    }

    /** Rempli à l'enregistrement (RegisterEvent DATA_COMPONENT_TYPE). */
    public static DataComponentType<Tag> COMPONENT;

    public static DataComponentType<Tag> createType() {
        return DataComponentType.<Tag>builder().persistent(Tag.CODEC).networkSynchronized(Tag.STREAM).build();
    }

    private MaterialNBT() {}

    public static boolean has(ItemStack stack) { return !stack.isEmpty() && stack.has(COMPONENT); }

    public static boolean has(FluidStack stack) { return !stack.isEmpty() && stack.has(COMPONENT); }

    public static MaterialData get(ItemStack stack) {
        Tag t = stack.isEmpty() ? null : stack.get(COMPONENT);
        return t == null ? MaterialData.natural() : t.data();
    }

    public static void set(ItemStack stack, MaterialData m) {
        if (!stack.isEmpty()) stack.set(COMPONENT, Tag.of(m));
    }

    public static MaterialData get(FluidStack stack) {
        Tag t = stack.isEmpty() ? null : stack.get(COMPONENT);
        return t == null ? MaterialData.natural() : t.data();
    }

    public static void set(FluidStack stack, MaterialData m) {
        if (!stack.isEmpty()) stack.set(COMPONENT, Tag.of(m));
    }

    /** Copie le composant matière d'une pile d'objet vers une pile de fluide (seau -> réservoir). */
    public static void copy(ItemStack from, FluidStack to) {
        if (has(from)) to.set(COMPONENT, from.get(COMPONENT));
    }

    public static void copy(FluidStack from, ItemStack to) {
        if (has(from)) to.set(COMPONENT, from.get(COMPONENT));
    }
}
