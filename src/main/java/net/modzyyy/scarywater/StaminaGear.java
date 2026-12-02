package net.modzyyy.scarywater;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

public final class StaminaGear {
    public static final TagKey<Item> DIVING_HELMETS = tag("diving_helmets");
    public static final TagKey<Item> EASIER_SWIMMING = tag("easier_swimming");
    public static final TagKey<Item> EASIER_TREADING = tag("easier_treading");
    public static final TagKey<Item> NO_SWIM_STAMINA = tag("no_swim_stamina");

    private static final String CREATE_HELMET_CLASS = "com.simibubi.create.content.equipment.armor.DivingHelmetItem";
    private static final String CREATE_BACKTANK_UTIL = "com.simibubi.create.content.equipment.armor.BacktankUtil";

    private static boolean looked = false;
    @Nullable
    private static Class<?> createHelmetClass;
    @Nullable
    private static Method createAllWithAir;
    @Nullable
    private static Method curiosInventory;
    @Nullable
    private static Method curiosFindFirst;
    @Nullable
    private static Method accessoriesGet;
    @Nullable
    private static Method accessoriesIsEquipped;

    private StaminaGear() {
    }

    private static TagKey<Item> tag(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ScaryWater.MODID, path));
    }

    public static boolean isWearing(LivingEntity entity, TagKey<Item> tag) {
        return isWearing(entity, stack -> stack.is(tag));
    }

    public static boolean isWearing(LivingEntity entity, Predicate<ItemStack> test) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor() && test.test(entity.getItemBySlot(slot))) {
                return true;
            }
        }

        lookUpApis();
        return isWearingCurio(entity, test) || isWearingAccessory(entity, test);
    }

    public static boolean hasWorkingDivingHelmet(LivingEntity entity) {
        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        lookUpApis();
        boolean createHelmet = createHelmetClass != null && createHelmetClass.isInstance(head.getItem());

        if (!createHelmet && !head.is(DIVING_HELMETS)) {
            return false;
        }

        if (!createHelmet || createAllWithAir == null) {
            return true;
        }

        try {
            return !((List<?>) createAllWithAir.invoke(null, entity)).isEmpty();
        } catch (ReflectiveOperationException | RuntimeException exception) {
            ScaryWater.LOGGER.warn("[Scary Water] Couldn't check Create backtank air; diving helmets will work without it.", exception);
            createAllWithAir = null;
            return true;
        }
    }

    private static boolean isWearingCurio(LivingEntity entity, Predicate<ItemStack> test) {
        if (curiosInventory == null || curiosFindFirst == null) {
            return false;
        }

        try {
            Optional<?> inventory = (Optional<?>) curiosInventory.invoke(null, entity);

            if (inventory.isEmpty()) {
                return false;
            }

            return ((Optional<?>) curiosFindFirst.invoke(inventory.get(), test)).isPresent();
        } catch (ReflectiveOperationException | RuntimeException exception) {
            ScaryWater.LOGGER.warn("[Scary Water] Couldn't read Curios slots; skipping Curios for swim stamina.", exception);
            curiosInventory = null;
            return false;
        }
    }

    private static boolean isWearingAccessory(LivingEntity entity, Predicate<ItemStack> test) {
        if (accessoriesGet == null || accessoriesIsEquipped == null) {
            return false;
        }

        try {
            Object capability = accessoriesGet.invoke(null, entity);
            return capability != null && (boolean) accessoriesIsEquipped.invoke(capability, test);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            ScaryWater.LOGGER.warn("[Scary Water] Couldn't read Accessories slots; skipping Accessories for swim stamina.", exception);
            accessoriesGet = null;
            return false;
        }
    }

    private static void lookUpApis() {
        if (looked) {
            return;
        }

        looked = true;
        ModList mods = ModList.get();

        if (mods.isLoaded("create")) {
            try {
                createHelmetClass = Class.forName(CREATE_HELMET_CLASS);
            } catch (ReflectiveOperationException | LinkageError exception) {
                ScaryWater.LOGGER.warn("[Scary Water] Create is installed but its diving helmet class wasn't found; "
                        + "only the scarywater:diving_helmets tag will be used.");
            }

            try {
                createAllWithAir = Class.forName(CREATE_BACKTANK_UTIL).getMethod("getAllWithAir", LivingEntity.class);
            } catch (ReflectiveOperationException | LinkageError exception) {
                ScaryWater.LOGGER.warn("[Scary Water] Create's backtank air check wasn't found; diving helmets will work without air.");
            }
        }

        if (mods.isLoaded("curios")) {
            try {
                curiosInventory = Class.forName("top.theillusivec4.curios.api.CuriosApi")
                        .getMethod("getCuriosInventory", LivingEntity.class);
                curiosFindFirst = Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler")
                        .getMethod("findFirstCurio", Predicate.class);
            } catch (ReflectiveOperationException | LinkageError exception) {
                ScaryWater.LOGGER.warn("[Scary Water] Curios is installed but its API wasn't found; Curios slots won't count for swim stamina.");
                curiosInventory = null;
            }
        }

        if (mods.isLoaded("accessories")) {
            try {
                Class<?> capability = Class.forName("io.wispforest.accessories.api.AccessoriesCapability");
                accessoriesGet = capability.getMethod("get", LivingEntity.class);
                accessoriesIsEquipped = capability.getMethod("isEquipped", Predicate.class);
            } catch (ReflectiveOperationException | LinkageError exception) {
                ScaryWater.LOGGER.warn("[Scary Water] Accessories is installed but its API wasn't found; Accessories slots won't count for swim stamina.");
                accessoriesGet = null;
            }
        }
    }
}
