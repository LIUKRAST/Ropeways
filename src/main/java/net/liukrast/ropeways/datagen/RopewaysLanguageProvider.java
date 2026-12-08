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
        addPrefixed("bullwheel.jammed", "Cable jammed: stations are driving it at different speeds");
        addPrefixed("bullwheel.size.small", "Small");
        addPrefixed("bullwheel.size.medium", "Medium");
        addPrefixed("bullwheel.size.large", "Large");
        addPrefixed("sheave.size", "Sheave size");
        addPrefixed("sheave.size.small", "Small");
        addPrefixed("sheave.size.medium", "Medium");
        addPrefixed("sheave.size.large", "Large");

        add("ropeways.ponder.sheave_guiding.header", "Guiding cables with Sheaves");
        add("ropeways.ponder.sheave_guiding.text_1", "The first Sheave after a Bullwheel must be at the same height");
        add("ropeways.ponder.sheave_guiding.text_2", "From there, the cable can climb freely");
        add("ropeways.ponder.sheave_guiding.text_3", "Sheaves can also bend the cable sideways");
        add("ropeways.ponder.sheave_guiding.text_4", "Right-click a Sheave while holding another Sheave...");
        add("ropeways.ponder.sheave_guiding.text_5", "...then right-click the Sheave where the curve should end");
        add("ropeways.ponder.sheave_guiding.text_6", "The Sheaves in between are added automatically, forming a smooth curve");
        add("ropeways.ponder.cable_grip.header", "Carrying structures with Cable Grips");
        add("ropeways.ponder.cable_grip.text_1", "Cable Grips hang structures from a cable");
        add("ropeways.ponder.cable_grip.text_2", "Use Super Glue to attach blocks to the Grip");
        add("ropeways.ponder.cable_grip.text_3", "Right-click the Grip to clamp it onto the cable");
        add("ropeways.ponder.cable_grip.text_4", "When the cable moves, the contraption travels along with it");
        add("ropeways.ponder.cable_grip.text_5", "Carriers slow down while passing through a Bullwheel station");
        add("ropeways.ponder.cable_grip.text_6", "The station speed can be changed on the Bullwheel");
        add("ropeways.ponder.bullwheel_rotation.header", "Transmitting rotation with Bullwheels");
        add("ropeways.ponder.bullwheel_rotation.text_1", "Bullwheels can transfer rotation through cables");
        add("ropeways.ponder.bullwheel_rotation.text_2", "Bullwheels must be at the same height");
        add("ropeways.ponder.bullwheel_rotation.text_3", "Rotation will be transmitted to the other Bullwheel");
        add("ropeways.ponder.bullwheel_rotation.text_4", "Connections can also be diagonal");
        add("ropeways.ponder.bullwheel_rotation.text_5", "A single circuit can connect more than two Bullwheels");
        add("ropeways.ponder.bullwheel_rotation.text_6", "Every Bullwheel in the circuit receives the rotation...");
        add("ropeways.ponder.bullwheel_rotation.text_7", "...and the stress capacity of the source is shared between them");
        add("ropeways.ponder.bullwheel_rotation.text_8", "Using a Wrench on a Bullwheel changes the thickness of the whole cable");
        add("ropeways.ponder.bullwheel_rotation.text_9", "Sneak-click a Bullwheel while holding Cable to remove one of its cables");
        add("ropeways.ponder.bullwheel_rotation.text_10", "Once the circuit is open, rotation is no longer transmitted");
        addPrefixed("cable.second_point", "Select a second wheel to connect");
        addPrefixed("cable.selection_cleared", "Selection Cleared");
        addPrefixed("cable.valid_connection", "Can Connect ✔");
        addPrefixed("cable.original_missing", "Original block removed, Sneak-click to reset");
        addPrefixed("cable.cannot_add_more_connections", "Cannot add more connections to this wheel");
        addPrefixed("cable.no_connection", "Cannot connect, the cable would branch off");
        addPrefixed("cable.bullwheel_axis", "Cannot connect Bullwheels facing different directions");
        addPrefixed("cable.bullwheel_height", "Bullwheels must be at the same height");
        addPrefixed("cable.bullwheel_aligned", "Bullwheels must be in line with each other");
        addPrefixed("cable.sheave_height", "Sheaves must be at the same height as the Bullwheel");
        addPrefixed("cable.sheave_aligned", "Sheaves must be in line with the Bullwheel");
        addPrefixed("cable.too_far", "Too far away");
        addPrefixed("cable.not_enough", "Not holding enough cables");
        addPrefixed("cable.removed", "Cable removed");
        addPrefixed("cable.circuit_closed", "Circuit closed: %s wheels, %s blocks of cable");
        addPrefixed("cable.size", "Cable thickness: %s px");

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
        addPrefixed("sheave_curve.no_connection", "Cannot connect, the cable would branch off");

        addPrefixed("assembly.no_rope", "Every Cable Grip must be right under a cable");
        addPrefixed("assembly.too_many_grips", "A carrier can have at most two Cable Grips");
        addPrefixed("assembly.ropes_not_parallel", "The two cables must be parallel loops of the same length");
        addPrefixed("assembly.too_close", "Too close to another carrier on this cable");
        addPrefixed("assembly.rope_full", "No room on this cable for another carrier");
        addPrefixed("assembly.second_rope", "This cable is the second cable of a double ropeway: use both cables");
    }
}
