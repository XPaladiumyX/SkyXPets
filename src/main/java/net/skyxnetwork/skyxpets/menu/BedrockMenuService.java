package net.skyxnetwork.skyxpets.menu;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.skyxnetwork.skyxpets.SkyXPetsPlugin;
import net.skyxnetwork.skyxpets.bedrock.BedrockForms;
import net.skyxnetwork.skyxpets.bedrock.UiButton;
import net.skyxnetwork.skyxpets.config.AccessoryOption;
import net.skyxnetwork.skyxpets.config.ColorOption;
import net.skyxnetwork.skyxpets.config.Messages;
import net.skyxnetwork.skyxpets.config.PetDefinition;
import net.skyxnetwork.skyxpets.config.PetRegistry;
import net.skyxnetwork.skyxpets.config.PluginConfig;
import net.skyxnetwork.skyxpets.config.VariantOption;
import net.skyxnetwork.skyxpets.data.DataService;
import net.skyxnetwork.skyxpets.data.OwnedPet;
import net.skyxnetwork.skyxpets.data.PlayerData;
import net.skyxnetwork.skyxpets.data.PlayerSession;
import net.skyxnetwork.skyxpets.naming.NameValidator;
import net.skyxnetwork.skyxpets.pet.FeedingService;
import net.skyxnetwork.skyxpets.pet.PetManager;
import net.skyxnetwork.skyxpets.pet.SoundService;
import net.skyxnetwork.skyxpets.util.Text;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * Floodgate/Cumulus version of the pet menu. Java players keep using
 * {@link MenuService}'s inventory menus.
 */
public final class BedrockMenuService {

    private final SkyXPetsPlugin plugin;
    private final Supplier<PluginConfig> config;
    private final Supplier<PetRegistry> pets;
    private final Supplier<Messages> messages;
    private final DataService dataService;
    private final PetManager petManager;
    private final FeedingService feedingService;
    private final SoundService soundService;
    private final BedrockForms forms;

    public BedrockMenuService(
        SkyXPetsPlugin plugin,
        Supplier<PluginConfig> config,
        Supplier<PetRegistry> pets,
        Supplier<Messages> messages,
        DataService dataService,
        PetManager petManager,
        FeedingService feedingService,
        SoundService soundService,
        BedrockForms forms
    ) {
        this.plugin = plugin;
        this.config = config;
        this.pets = pets;
        this.messages = messages;
        this.dataService = dataService;
        this.petManager = petManager;
        this.feedingService = feedingService;
        this.soundService = soundService;
        this.forms = forms;
    }

    public boolean openMain(Player player) {
        if (!this.forms.isBedrock(player)) {
            return false;
        }

        PlayerData data = this.readyData(player);
        if (data == null) {
            return true;
        }

        List<UiButton> buttons = new ArrayList<>();
        for (PetDefinition definition : this.pets.get().ordered()) {
            OwnedPet pet = data.ownedPet(definition.id());
            if (pet != null && !pet.revoked()) {
                buttons.add(new UiButton(
                    this.form("<white>" + pet.effectiveName(definition) + "</white> <dark_gray>[Lvl " + pet.level() + "]</dark_gray>"),
                    null,
                    p -> this.openDetails(p, definition.id())
                ));
            } else {
                buttons.add(new UiButton(
                    this.form("<dark_gray>" + definition.displayName() + " (locked)</dark_gray>"),
                    null,
                    this::sendStore
                ));
            }
        }

        buttons.add(new UiButton(this.form("<white>Settings</white>"), null, this::openSettings));
        buttons.add(new UiButton(this.form("<red>Close</red>"), null, this.forms::close));

        OwnedPet active = data.activePet(this.pets.get());
        String activeLine = active == null
            ? "<gray>Active pet: <red>none</red></gray>"
            : "<gray>Active pet: <white>" + active.effectiveName(this.pets.get().get(active.petId())) + "</white></gray>";
        String content = "<gray>Choose a pet to manage it.</gray>\n" + activeLine;

        this.soundService.playOpen(player);
        return this.forms.openDynamic(player, this.form("<dark_gray>My Pets</dark_gray>"), this.form(content), buttons);
    }

    private void openDetails(Player player, String petId) {
        PlayerData data = this.readyData(player);
        PetDefinition definition = this.pets.get().get(petId);
        OwnedPet pet = data == null ? null : data.ownedPet(petId);
        if (data == null || definition == null || pet == null || pet.revoked()) {
            this.openMain(player);
            return;
        }

        PluginConfig current = this.config.get();
        int required = current.leveling().curve().requiredFor(pet.level());
        boolean max = pet.level() >= current.leveling().maxLevel();
        String xpLine = max ? "MAX" : pet.xp() + "/" + required;
        boolean isActive = petId.equals(data.settings().activePetId());

        StringBuilder content = new StringBuilder();
        content.append("<white>").append(pet.effectiveName(definition)).append("</white>")
            .append(" <dark_gray>[Lvl ").append(pet.level()).append("]</dark_gray>\n");
        content.append("<gray>").append(String.join("\n", definition.description())).append("</gray>\n");
        content.append("<gray>XP: <white>").append(xpLine).append("</white></gray>\n");
        content.append("<gray>Status: ").append(isActive ? "<green>active</green>" : "<yellow>stored</yellow>").append("</gray>\n\n");
        content.append("<white>Compatible foods</white>\n");
        for (Map.Entry<Material, Integer> food : definition.foods().entrySet()) {
            content.append("<gray>• </gray><white>").append(this.prettyMaterial(food.getKey()))
                .append("</white><dark_gray> (+").append(food.getValue()).append(" XP)</dark_gray>\n");
        }

        List<UiButton> buttons = new ArrayList<>();
        if (isActive) {
            buttons.add(new UiButton(this.form("<red>Store away</red>"), null, p -> this.away(p, petId)));
        } else {
            buttons.add(new UiButton(this.form("<green>Summon</green>"), null, p -> this.summon(p, petId)));
        }
        buttons.add(new UiButton(this.form("<white>Feed 1</white>"), null,
            p -> this.feed(p, petId, FeedingService.Mode.ONE)));
        buttons.add(new UiButton(this.form("<white>Feed a stack</white>"), null,
            p -> this.feed(p, petId, FeedingService.Mode.STACK)));
        buttons.add(new UiButton(this.form("<white>Feed all</white>"), null,
            p -> this.feed(p, petId, FeedingService.Mode.ALL)));
        buttons.add(new UiButton(this.form("<white>Customize</white>"), null,
            p -> this.openCustomize(p, petId)));
        buttons.add(new UiButton(this.form("<white>Back</white>"), null, this::openMain));

        this.soundService.playOpen(player);
        this.forms.openDynamic(player, this.form("<dark_gray>" + pet.effectiveName(definition) + "</dark_gray>"),
            this.form(content.toString()), buttons);
    }

    private void openCustomize(Player player, String petId) {
        PlayerData data = this.readyData(player);
        PetDefinition definition = this.pets.get().get(petId);
        OwnedPet pet = data == null ? null : data.ownedPet(petId);
        if (data == null || definition == null || pet == null) {
            this.openMain(player);
            return;
        }

        List<UiButton> buttons = new ArrayList<>();
        buttons.add(new UiButton(this.form("<white>Rename</white>"), null, p -> this.openRename(p, petId)));
        buttons.add(new UiButton(this.form("<white>Name color</white>"), null, p -> this.openColors(p, petId)));
        buttons.add(new UiButton(this.form("<white>Variant</white>"), null, p -> this.openVariants(p, petId)));
        buttons.add(new UiButton(this.form("<white>Accessory</white>"), null, p -> this.openAccessories(p, petId)));
        buttons.add(new UiButton(this.form("<white>Back</white>"), null, p -> this.openDetails(p, petId)));

        String content = "<white>" + pet.effectiveName(definition) + "</white>\n"
            + "<gray>Rename or customize this pet.</gray>";
        this.forms.openDynamic(player, this.form("<dark_gray>Customize</dark_gray>"), this.form(content), buttons);
    }

    private void openSettings(Player player) {
        PlayerData data = this.readyData(player);
        if (data == null) {
            return;
        }

        List<UiButton> buttons = new ArrayList<>();
        if (data.settings().hidden()) {
            buttons.add(new UiButton(this.form("<green>Show my pet</green>"), null, p -> this.setHidden(p, false)));
        } else {
            buttons.add(new UiButton(this.form("<red>Hide my pet</red>"), null, p -> this.setHidden(p, true)));
        }
        buttons.add(new UiButton(
            this.form("<white>Pet sounds: " + (data.settings().soundsEnabled() ? "<green>On</green>" : "<red>Off</red>") + "</white>"),
            null,
            this::toggleSounds
        ));
        buttons.add(new UiButton(
            this.form("<white>Pet particles: " + (data.settings().particlesEnabled() ? "<green>On</green>" : "<red>Off</red>") + "</white>"),
            null,
            this::toggleParticles
        ));
        buttons.add(new UiButton(this.form("<white>Back</white>"), null, this::openMain));

        String content = "<gray>Control how your pet is displayed.</gray>";
        this.forms.openDynamic(player, this.form("<dark_gray>Settings</dark_gray>"), this.form(content), buttons);
    }

    private void openColors(Player player, String petId) {
        PlayerData data = this.readyData(player);
        PetDefinition definition = this.pets.get().get(petId);
        OwnedPet pet = data == null ? null : data.ownedPet(petId);
        if (data == null || definition == null || pet == null) {
            this.openMain(player);
            return;
        }

        String selected = pet.colorId() == null ? this.config.get().colors().defaultColorId() : pet.colorId();
        List<UiButton> buttons = new ArrayList<>();
        for (ColorOption option : this.config.get().colors().options().values()) {
            int unlock = option.unlockLevel();
            String state = option.id().equals(selected) ? " <green>[selected]</green>"
                : (pet.level() < unlock ? " <dark_gray>[lvl " + unlock + "]</dark_gray>" : "");
            buttons.add(new UiButton(this.form("<white>" + option.displayName() + "</white>" + state), null,
                p -> this.selectColor(p, petId, option.id())));
        }
        buttons.add(new UiButton(this.form("<white>Back</white>"), null, p -> this.openCustomize(p, petId)));

        String content = "<gray>Choose a name color for <white>" + pet.effectiveName(definition) + "</white>.</gray>";
        this.forms.openDynamic(player, this.form("<dark_gray>Name color</dark_gray>"), this.form(content), buttons);
    }

    private void openVariants(Player player, String petId) {
        PlayerData data = this.readyData(player);
        PetDefinition definition = this.pets.get().get(petId);
        OwnedPet pet = data == null ? null : data.ownedPet(petId);
        if (data == null || definition == null || pet == null) {
            this.openMain(player);
            return;
        }
        if (!definition.hasVariants()) {
            this.messages.get().send(player, "no_variants");
            this.openCustomize(player, petId);
            return;
        }

        String selected = pet.variantId() == null ? definition.defaultVariant() : pet.variantId();
        List<UiButton> buttons = new ArrayList<>();
        for (VariantOption option : definition.variants().values()) {
            String state = option.id().equals(selected) ? " <green>[selected]</green>"
                : (pet.level() < option.unlockLevel() ? " <dark_gray>[lvl " + option.unlockLevel() + "]</dark_gray>" : "");
            buttons.add(new UiButton(this.form("<white>" + option.displayName() + "</white>" + state), null,
                p -> this.selectVariant(p, petId, option.id())));
        }
        buttons.add(new UiButton(this.form("<white>Back</white>"), null, p -> this.openCustomize(p, petId)));

        this.forms.openDynamic(player, this.form("<dark_gray>Pet variant</dark_gray>"),
            this.form("<gray>Choose a variant for <white>" + pet.effectiveName(definition) + "</white>.</gray>"), buttons);
    }

    private void openAccessories(Player player, String petId) {
        PlayerData data = this.readyData(player);
        PetDefinition definition = this.pets.get().get(petId);
        OwnedPet pet = data == null ? null : data.ownedPet(petId);
        if (data == null || definition == null || pet == null) {
            this.openMain(player);
            return;
        }
        if (!definition.hasAccessories()) {
            this.messages.get().send(player, "no_accessories");
            this.openCustomize(player, petId);
            return;
        }

        List<UiButton> buttons = new ArrayList<>();
        for (AccessoryOption option : definition.accessories().values()) {
            int unlock = option.unlockLevel();
            String state = option.id().equals(pet.accessoryId()) ? " <green>[equipped]</green>"
                : (pet.level() < unlock ? " <dark_gray>[lvl " + unlock + "]</dark_gray>" : "");
            buttons.add(new UiButton(this.form("<white>" + option.displayName() + "</white>" + state), null,
                p -> this.selectAccessory(p, petId, option.id())));
        }
        if (pet.accessoryId() != null) {
            buttons.add(new UiButton(this.form("<red>Remove accessory</red>"), null,
                p -> this.selectAccessory(p, petId, null)));
        }
        buttons.add(new UiButton(this.form("<white>Back</white>"), null, p -> this.openCustomize(p, petId)));

        this.forms.openDynamic(player, this.form("<dark_gray>Accessory</dark_gray>"),
            this.form("<gray>Choose an accessory for <white>" + pet.effectiveName(definition) + "</white>.</gray>"), buttons);
    }

    private void openRename(Player player, String petId) {
        PlayerData data = this.readyData(player);
        PetDefinition definition = this.pets.get().get(petId);
        OwnedPet pet = data == null ? null : data.ownedPet(petId);
        if (data == null || definition == null || pet == null) {
            this.openMain(player);
            return;
        }

        int unlock = this.config.get().leveling().rewards().naming();
        if (pet.level() < unlock) {
            this.messages.get().send(player, "rename_locked", Map.of("level", Integer.toString(unlock)));
            this.openCustomize(player, petId);
            return;
        }

        String current = pet.customName() == null ? "" : pet.customName();
        this.forms.openInput(
            player,
            this.form("<dark_gray>Rename pet</dark_gray>"),
            this.form("<gray>Enter a name for <white>" + pet.effectiveName(definition) + "</white>.</gray>"),
            this.form("<white>Name</white>"),
            this.form("<gray>3 to 16 characters</gray>"),
            current,
            (p, value) -> this.applyRename(p, petId, value)
        );
    }

    private void summon(Player player, String petId) {
        PlayerData data = this.readyData(player);
        PetDefinition definition = this.pets.get().get(petId);
        if (data == null || definition == null || !data.owns(petId)) {
            this.messages.get().send(player, "not_owned");
            return;
        }
        if (petId.equals(data.settings().activePetId())) {
            this.messages.get().send(player, "already_active");
            this.openDetails(player, petId);
            return;
        }
        if (!this.petManager.canSpawn(player)) {
            this.messages.get().send(player, "world_disabled");
            return;
        }

        data.settings(data.settings().withActivePet(petId));
        this.dataService.markDirty(this.dataService.session(player));
        if (this.petManager.spawnActive(player)) {
            this.messages.get().send(player, "summoned", Map.of("pet", definition.displayName()));
        }
        this.openDetails(player, petId);
    }

    private void away(Player player, String petId) {
        PlayerData data = this.readyData(player);
        if (data == null) {
            return;
        }

        data.settings(data.settings().withActivePet(null));
        this.dataService.markDirty(this.dataService.session(player));
        this.petManager.remove(player);
        this.messages.get().send(player, "away");
        this.openDetails(player, petId);
    }

    private void feed(Player player, String petId, FeedingService.Mode mode) {
        this.feedingService.feed(player, petId, mode);
        this.openDetails(player, petId);
    }

    private void setHidden(Player player, boolean hidden) {
        PlayerData data = this.readyData(player);
        if (data == null) {
            return;
        }

        data.settings(data.settings().withHidden(hidden));
        this.dataService.markDirty(this.dataService.session(player));
        this.petManager.refresh(player);
        this.messages.get().send(player, hidden ? "hidden_on" : "hidden_off");
        this.openSettings(player);
    }

    private void toggleSounds(Player player) {
        PlayerData data = this.readyData(player);
        if (data == null) {
            return;
        }

        boolean enabled = !data.settings().soundsEnabled();
        data.settings(data.settings().withSounds(enabled));
        this.dataService.markDirty(this.dataService.session(player));
        this.messages.get().send(player, enabled ? "setting_sounds_on" : "setting_sounds_off");
        this.openSettings(player);
    }

    private void toggleParticles(Player player) {
        PlayerData data = this.readyData(player);
        if (data == null) {
            return;
        }

        boolean enabled = !data.settings().particlesEnabled();
        data.settings(data.settings().withParticles(enabled));
        this.dataService.markDirty(this.dataService.session(player));
        this.messages.get().send(player, enabled ? "setting_particles_on" : "setting_particles_off");
        this.openSettings(player);
    }

    private void selectColor(Player player, String petId, String colorId) {
        PlayerData data = this.readyData(player);
        OwnedPet pet = data == null ? null : data.ownedPet(petId);
        ColorOption option = this.config.get().colors().options().get(colorId);
        if (data == null || pet == null || option == null) {
            return;
        }

        if (pet.level() < option.unlockLevel()) {
            this.messages.get().send(player, "color_locked", Map.of("level", Integer.toString(option.unlockLevel())));
            this.soundService.playError(player);
        } else {
            pet.colorId(option.id());
            this.dataService.markDirty(this.dataService.session(player));
            this.petManager.refresh(player);
            this.messages.get().send(player, "color_set", Map.of("color", option.displayName()));
        }
        this.openColors(player, petId);
    }

    private void selectVariant(Player player, String petId, String variantId) {
        PlayerData data = this.readyData(player);
        PetDefinition definition = this.pets.get().get(petId);
        OwnedPet pet = data == null ? null : data.ownedPet(petId);
        VariantOption option = definition == null ? null : definition.variants().get(variantId);
        if (data == null || pet == null || option == null) {
            return;
        }

        if (pet.level() < option.unlockLevel()) {
            this.messages.get().send(player, "variant_locked", Map.of("level", Integer.toString(option.unlockLevel())));
            this.soundService.playError(player);
        } else {
            pet.variantId(option.id());
            this.dataService.markDirty(this.dataService.session(player));
            this.petManager.refresh(player);
            this.messages.get().send(player, "variant_set", Map.of("variant", option.displayName()));
        }
        this.openVariants(player, petId);
    }

    private void selectAccessory(Player player, String petId, String accessoryId) {
        PlayerData data = this.readyData(player);
        PetDefinition definition = this.pets.get().get(petId);
        OwnedPet pet = data == null ? null : data.ownedPet(petId);
        if (data == null || pet == null || definition == null) {
            return;
        }

        if (accessoryId == null) {
            pet.accessoryId(null);
            this.dataService.markDirty(this.dataService.session(player));
            this.petManager.refresh(player);
            this.messages.get().send(player, "accessory_none");
            this.openAccessories(player, petId);
            return;
        }

        AccessoryOption option = definition.accessories().get(accessoryId);
        if (option == null) {
            return;
        }
        if (pet.level() < option.unlockLevel()) {
            this.messages.get().send(player, "accessory_locked", Map.of("level", Integer.toString(option.unlockLevel())));
            this.soundService.playError(player);
        } else {
            if (option.id().equals(pet.accessoryId())) {
                pet.accessoryId(null);
                this.messages.get().send(player, "accessory_none");
            } else {
                pet.accessoryId(option.id());
                this.messages.get().send(player, "accessory_set", Map.of("accessory", option.displayName()));
            }
            this.dataService.markDirty(this.dataService.session(player));
            this.petManager.refresh(player);
        }
        this.openAccessories(player, petId);
    }

    private void applyRename(Player player, String petId, String input) {
        PlayerData data = this.readyData(player);
        PetDefinition definition = this.pets.get().get(petId);
        OwnedPet pet = data == null ? null : data.ownedPet(petId);
        if (data == null || definition == null || pet == null) {
            return;
        }

        NameValidator validator = new NameValidator(
            this.config.get().naming().minLength(),
            this.config.get().naming().maxLength(),
            this.config.get().naming().blockedWords()
        );
        NameValidator.Result result = validator.validate(input == null ? "" : input);
        if (!result.valid()) {
            this.messages.get().send(player, result.reason() == NameValidator.Reason.BLOCKED ? "rename_blocked" : "rename_invalid");
            this.openRename(player, petId);
            return;
        }

        pet.customName(result.normalized());
        this.dataService.markDirty(this.dataService.session(player));
        this.petManager.refresh(player);
        this.messages.get().send(player, "rename_success", Map.of("name", result.normalized()));
        this.openDetails(player, petId);
    }

    private void sendStore(Player player) {
        String link = this.config.get().store().link();
        if (link == null || link.isBlank()) {
            this.messages.get().send(player, "store_missing");
        } else {
            this.messages.get().send(player, "store_line", Map.of("link", link));
        }
    }

    private PlayerData readyData(Player player) {
        PlayerSession session = this.dataService.session(player);
        if (session != null && session.ready() && session.data() != null && this.dataService.databaseReady()) {
            return session.data();
        }

        this.messages.get().send(player, this.dataService.databaseReady() ? "loading" : "data_unavailable");
        return null;
    }

    private String form(String miniMessage) {
        return LegacyComponentSerializer.legacySection().serialize(Text.mm(miniMessage == null ? "" : miniMessage));
    }

    private String prettyMaterial(Material material) {
        String[] parts = material.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return builder.toString();
    }
}
