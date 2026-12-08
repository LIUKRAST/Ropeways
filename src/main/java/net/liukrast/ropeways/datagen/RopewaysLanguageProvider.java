package net.liukrast.ropeways.datagen;

import net.liukrast.constants.LanguageHelper;
import net.liukrast.ropeways.Ropeways;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

public class RopewaysLanguageProvider extends LanguageProvider implements LanguageHelper {
    public RopewaysLanguageProvider(PackOutput output) {
        super(output, Ropeways.CONSTANTS.getModId(), "en_us");
    }

    @Override
    public String getModId() {
        return Ropeways.CONSTANTS.getModId();
    }

    @Override
    protected void addTranslations() {
        addReplaced("itemGroup.%s", "Create: Ropeways");

        Ropeways.CONSTANTS.getElementEntries(BuiltInRegistries.ITEM)
                .forEach(e -> add(e.getValue().getDescriptionId(), autoName(e.getKey())));
        Ropeways.CONSTANTS.getElementEntries(BuiltInRegistries.ENTITY_TYPE)
                .forEach(e -> add(e.getValue().getDescriptionId(), autoName(e.getKey())));

        addPrefixed("bullwheel.station_speed", "Speed in station");
        addPrefixed("bullwheel.size", "Bullwheel size");
        addPrefixed("bullwheel.jammed", "Rope jammed: stations are driving it at different speeds");
        addPrefixed("bullwheel.size.small", "Small");
        addPrefixed("bullwheel.size.medium", "Medium");
        addPrefixed("bullwheel.size.large", "Large");
        addPrefixed("sheave.size", "Sheave size");
        addPrefixed("sheave.size.small", "Small");
        addPrefixed("sheave.size.medium", "Medium");
        addPrefixed("sheave.size.large", "Large");

        addPrefixed("rope.second_point", "Select a second wheel to connect");
        addPrefixed("rope.selection_cleared", "Selection Cleared");
        addPrefixed("rope.valid_connection", "Can Connect ✔");
        addPrefixed("rope.original_missing", "Original block removed, Sneak-click to reset");
        addPrefixed("rope.cannot_add_more_connections", "Cannot add more connections to this wheel");
        addPrefixed("rope.no_connection", "Cannot connect, the rope would branch off");
        addPrefixed("rope.bullwheel_axis", "Cannot connect Bullwheels facing different directions");
        addPrefixed("rope.bullwheel_height", "Bullwheels must be at the same height");
        addPrefixed("rope.bullwheel_aligned", "Bullwheels must be in line with each other");
        addPrefixed("rope.too_far", "Too far away");
        addPrefixed("rope.not_enough", "Not holding enough ropes");
        addPrefixed("rope.removed", "Rope removed");
        addPrefixed("rope.circuit_closed", "Circuit closed: %s wheels, %s blocks of rope");
        addPrefixed("rope.size", "Rope thickness: %s px");

        addPrefixed("sheave_curve.second_point", "Place a Sheave or select a second Sheave");
        addPrefixed("sheave_curve.selection_cleared", "Selection Cleared");
        addPrefixed("sheave_curve.valid_connection", "Can Connect ✔");
        addPrefixed("sheave_curve.original_missing", "Original block removed, Sneak-click to reset");
        addPrefixed("sheave_curve.invalid_target", "Can only connect to another Sheave");
        addPrefixed("sheave_curve.vertical", "Cannot curve from a Sheave on a floor or ceiling");
        addPrefixed("sheave_curve.cannot_add_more_connections", "Cannot add more connections to this Sheave");
        addPrefixed("sheave_curve.too_short", "Too close together");
        addPrefixed("sheave_curve.too_long", "Too far away");
        addPrefixed("sheave_curve.too_steep", "Slope too steep");
        addPrefixed("sheave_curve.too_sharp", "Turn too sharp");
        addPrefixed("sheave_curve.not_enough", "Not holding enough sheaves");
        addPrefixed("sheave_curve.already_connected", "Sheaves are already connected");
        addPrefixed("sheave_curve.target_full", "Cannot add more connections to that Sheave");
        addPrefixed("sheave_curve.no_connection", "Cannot connect, the rope would branch off");

        addPrefixed("assembly.no_rope", "Every Rope Grip must be right under a rope");
        addPrefixed("assembly.too_many_grips", "A carrier can have at most two Rope Grips");
        addPrefixed("assembly.ropes_not_parallel", "The two ropes must be parallel loops of the same length");
        addPrefixed("assembly.too_close", "Too close to another carrier on this rope");
        addPrefixed("assembly.rope_full", "No room on this rope for another carrier");
        addPrefixed("assembly.second_rope", "This rope is the second rope of a double ropeway: use both ropes");
    }
}
