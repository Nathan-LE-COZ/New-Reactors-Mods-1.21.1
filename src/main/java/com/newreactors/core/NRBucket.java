package com.newreactors.core;

import com.newreactors.material.MaterialNBT;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;

/**
 * Seau plein d'un fluide du mod. La capability fluide ({@link Wrapper}) garde les données matière
 * (composant newreactors:material, enrichissement de l'UF6) dans les deux sens.
 * Le ramassage d'une source posée est géré par le jeu (LiquidBlock + BaseFlowingFluid.getBucket).
 */
public class NRBucket extends BucketItem {

    public NRBucket(Fluid fluid, Properties props) {
        super(fluid, props);
    }

    public Fluid getFluid() { return content; }

    /** FluidBucketWrapper qui transporte le composant matière. */
    public static final class Wrapper extends FluidBucketWrapper {
        public Wrapper(ItemStack container) { super(container); }

        @Override
        public FluidStack getFluid() {
            if (!(container.getItem() instanceof NRBucket b)) return super.getFluid();
            FluidStack fs = new FluidStack(b.content, FluidType.BUCKET_VOLUME);
            MaterialNBT.copy(container, fs);
            return fs;
        }

        @Override
        protected void setFluid(FluidStack fs) {
            if (fs.isEmpty()) { super.setFluid(fs); return; }
            container = FluidUtil.getFilledBucket(fs);
            MaterialNBT.copy(fs, container);
        }
    }
}
