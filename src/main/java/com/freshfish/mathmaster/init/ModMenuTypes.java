package com.freshfish.mathmaster.init;

import com.freshfish.mathmaster.MathMaster;
import com.freshfish.mathmaster.menu.BookshelfQuizMenu;
import com.freshfish.mathmaster.menu.MathMasterGuideMenu;
import com.freshfish.mathmaster.menu.InsightQuizMenu;
import com.freshfish.mathmaster.menu.AxiomDeductionMenu;
import com.freshfish.mathmaster.menu.AxiomCaseMenu;
import com.freshfish.mathmaster.menu.DistributionImprinterMenu;
import com.freshfish.mathmaster.menu.DigitalPortalMenu;
import com.freshfish.mathmaster.menu.LuoshuMenu;
import com.freshfish.mathmaster.menu.ZenosDreamExitMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.flag.FeatureFlags;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public class ModMenuTypes {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, MathMaster.MODID);

    public static final Supplier<MenuType<BookshelfQuizMenu>> BOOKSHELF_QUIZ =
            MENUS.register("bookshelf_quiz", () -> IMenuTypeExtension.create(BookshelfQuizMenu::new));

    public static final Supplier<MenuType<MathMasterGuideMenu>> MATHMASTER_GUIDE =
            MENUS.register("mathmaster_guide", () -> IMenuTypeExtension.create(MathMasterGuideMenu::new));

    public static final Supplier<MenuType<InsightQuizMenu>> INSIGHT_QUIZ =
            MENUS.register("insight_quiz", () -> IMenuTypeExtension.create(InsightQuizMenu::new));

    public static final Supplier<MenuType<AxiomDeductionMenu>> AXIOM_DEDUCTION_TABLE =
            MENUS.register("axiom_deduction_table", () -> IMenuTypeExtension.create(AxiomDeductionMenu::new));

    public static final Supplier<MenuType<AxiomCaseMenu>> AXIOM_CASE =
            MENUS.register("axiom_case", () -> IMenuTypeExtension.create(AxiomCaseMenu::new));

    public static final Supplier<MenuType<DistributionImprinterMenu>> DISTRIBUTION_IMPRINTER =
            MENUS.register("distribution_imprinter",
                    () -> new MenuType<>(DistributionImprinterMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final Supplier<MenuType<LuoshuMenu>> LUOSHU_DEVELOPING_TABLE =
            MENUS.register("luoshu_developing_table", () -> new MenuType<>(LuoshuMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final Supplier<MenuType<ZenosDreamExitMenu>> ZENOS_DREAM_EXIT =
            MENUS.register("zenos_dream_exit", () -> new MenuType<>(ZenosDreamExitMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final Supplier<MenuType<DigitalPortalMenu>> DIGITAL_PORTAL =
            MENUS.register("digital_portal", () -> new MenuType<>(DigitalPortalMenu::new, FeatureFlags.DEFAULT_FLAGS));
}
