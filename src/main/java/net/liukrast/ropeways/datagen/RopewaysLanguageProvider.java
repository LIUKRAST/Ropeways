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
        addPrefixed("simulated_section.ropeways", "Ropeways");

        Ropeways.CONSTANTS.getElementEntries(BuiltInRegistries.ITEM)
                .forEach(e -> add(e.getValue().getDescriptionId(), autoName(e.getKey())));
        Ropeways.CONSTANTS.getElementEntries(BuiltInRegistries.ENTITY_TYPE)
                .forEach(e -> add(e.getValue().getDescriptionId(), autoName(e.getKey())));

        addPrefixed("bullwheel.station_speed.too_low", "Too many contraptions on this line for that speed: the lowest is %s%%");
        addPrefixed("bullwheel.station_speed.too_many", "Too many contraptions on this line to slow down in station");
        addPrefixed("cable_grip.mode", "Contraption type");
        addPrefixed("cable_car_controls.mode", "Behaviour");
        addPrefixed("cable_car_controls.mode.button", "Button: short pulse");
        addPrefixed("cable_car_controls.mode.lever", "Lever: stays on until clicked again");
        addPrefixed("cable_car_printer.count", "Contraptions on the line");
        addPrefixed("cable_car_printer.cable_cars", "Contraptions");
        addPrefixed("cable_car_printer.warning.not_aligned", "Not placed on a cable");
        addPrefixed("cable_car_printer.warning.no_model", "No model: pass a contraption through the printer");
        addPrefixed("cable_car_printer.warning.physics", "Physics contraptions on this line: the printer only works with regular contraptions");
        addPrefixed("cable_car_printer.title", "Cable Car Printer:");
        addPrefixed("cable_car_printer.printed", "%s out of %s printed");
        addPrefixed("cable_car_printer.missing", "Missing materials for the next copy:");
        addPrefixed("cable_signal_link.title", "Cable Signal Link:");
        addPrefixed("cable_signal_link.connected", "Connected to a cable line");
        addPrefixed("cable_signal_link.not_connected", "Not attached to a bullwheel or sheave on a cable line");
        addPrefixed("cable_grip.mode.contraption", "Contraption");
        addPrefixed("cable_grip.mode.physics", "Physics (Aeronautics)");
        addPrefixed("cable_grip.style.standard", "Standard");
        addPrefixed("cable_grip.style.large", "Large");
        add("blocknet.category.ropeways.cable_grip", "Cable Grip");
        add("blocknet.setting.ropeways.style", "Style");
        add("blocknet.setting.ropeways.flipped", "Flipped");
        add("blocknet.setting.ropeways.flipped.description", "Turns the grip around, to the other side of the cable");
        add("blocknet.category.ropeways.bullwheel", "Bullwheel");
        add("blocknet.setting.ropeways.cable_thickness", "Cable thickness");
        add("blocknet.setting.ropeways.cable_thickness.description", "Thickness of the cable in pixels, for the whole cable line");
        add("blocknet.setting.ropeways.cable_side", "Cable side");
        add("blocknet.setting.ropeways.cable_side.description", "Side of the wheel the cable passes on. Auto picks it from the wheels around");
        add("blocknet.setting.ropeways.bullwheel_size", "Size");
        add("blocknet.setting.ropeways.station_speed", "Speed in station");
        add("blocknet.setting.ropeways.station_speed.description", "Speed of the cabins at this wheel, compared to the cable");
        addPrefixed("bullwheel.cable_side.auto", "Auto");
        addPrefixed("bullwheel.cable_side.up", "Up");
        addPrefixed("bullwheel.cable_side.down", "Down");
        addPrefixed("bullwheel.cable_side.north", "North");
        addPrefixed("bullwheel.cable_side.south", "South");
        addPrefixed("bullwheel.cable_side.east", "East");
        addPrefixed("bullwheel.cable_side.west", "West");
        addPrefixed("bullwheel.network", "Network information");
        addPrefixed("bullwheel.cable_length", "of cable");
        addPrefixed("bullwheel.contraption", "contraption");
        addPrefixed("bullwheel.contraptions", "contraptions");
        addPrefixed("bullwheel.jammed", "Cable jammed: stations are driving it at different speeds");
        addPrefixed("bullwheel.size.small", "Small");
        addPrefixed("bullwheel.size.medium", "Medium");
        addPrefixed("bullwheel.size.large", "Large");
        addPrefixed("piste_marker.number", "Marker number");
        addPrefixed("snow_groomer.blade_height", "Blade height (snow layers)");
        addPrefixed("snow_cannon.target_set", "Target selected");
        addPrefixed("snow_cannon.no_target", "No target selected: sneak and right click a block while holding the Snow Cannon Turret");
        addPrefixed("snow_cannon.out_of_range", "Target is out of range");
        addPrefixed("snow_cannon.targeting", "Snow Cannon Turret aimed at [%s, %s, %s]");
        addPrefixed("sheave.size", "Sheave size");
        addPrefixed("sheave.size.small", "Small");
        addPrefixed("sheave.size.medium", "Medium");
        addPrefixed("sheave.size.large", "Large");
        addPrefixed("sheave.yaw", "Wheel rotation");
        addPrefixed("sheave.offset", "Wheel shift");

        add("block.ropeways.iron_seat.tooltip.summary", "A sturdy _Seat_ for _chairlifts_. When a moving _contraption_ carrying it runs into a player, the player _boards automatically_. Comes in a variety of colours.");
        add("block.ropeways.iron_seat.tooltip.condition1", "Right click on Seat");
        add("block.ropeways.iron_seat.tooltip.behaviour1", "Sits the player on the _Seat_. Press L-shift to leave the _Seat_.");
        add("block.ropeways.iron_seat.tooltip.condition2", "When a moving Seat reaches a player");
        add("block.ropeways.iron_seat.tooltip.behaviour2", "The player _boards_ without clicking. _Sneak_ to let it pass by.");

        add("block.ropeways.cable_car_controls.tooltip.summary", "A button or lever for _contraptions_ on a cable that powers the blocks around it and sends its signal on a _Redstone Link_ frequency, even while riding a moving _contraption_.");
        add("block.ropeways.cable_car_controls.tooltip.condition1", "Right click");
        add("block.ropeways.cable_car_controls.tooltip.behaviour1", "As a _button_ it sends a short _pulse_; as a _lever_ it stays on until clicked again. Choose with the value box between the two frequency slots.");

        add("block.ropeways.cable_observer.tooltip.summary", "Emits a _redstone signal_ while a _Cable Grip_ passes through it. Place it on a straight _cable_ span, or tangent to a _bullwheel_ like the _Cable Car Printer_: its lights turn on when it is aligned.");
        add("block.ropeways.cable_signal_link.tooltip.summary", "A _Redstone Link_ that sends its signal along the _cable_ instead of through the air. Attach it to a _bullwheel_ or _sheave_: links on the same line share their frequencies at any distance, even if the chunks in between are not loaded.");
        add("block.ropeways.cable_signal_link.tooltip.condition1", "Sneak + right click or wrench");
        add("block.ropeways.cable_signal_link.tooltip.behaviour1", "Switches between _transmitter_ and _receiver_. A transmitter keeps its last signal on the line while its station is unloaded.");
        add("block.ropeways.snow_groomer.tooltip.summary", "Smooths _snow_ when mounted on a moving _contraption_ or on an _Aeronautics_ vehicle. Unlike a _Mechanical Plough_ it only cuts the snow _above its blade_, leaving the layers below untouched.");
        add("block.ropeways.snow_groomer.tooltip.condition1", "When moved");
        add("block.ropeways.snow_groomer.tooltip.behaviour1", "Trims _snow layers_, _snow blocks_ and the snow around _Piste Markers_ down to the _blade height_.");

        add("subtitles.ropeways.block.snow_cannon.shoot", "Snow Cannon shoots");
        add("subtitles.ropeways.block.bullwheel.loop", "Bullwheel turns");
        add("subtitles.ropeways.block.sheave.roller", "Grip rolls over a Sheave");
        add("subtitles.ropeways.ambient.cable.loop", "Cable hums");

        add("ropeways.ponder.snow_cannon.header", "Making snow with Snow Cannons");
        add("ropeways.ponder.snow_cannon.text_1", "Snow Cannons can produce snow...");
        add("ropeways.ponder.snow_cannon.text_2", "...as long as they are given rotation and water...");
        add("ropeways.ponder.snow_cannon.text_3", "...then they start shooting snow in front of them");
        add("ropeways.ponder.snow_cannon.text_4", "Snow that piles up too steeply settles on its own");
        add("ropeways.ponder.snow_cannon.text_5", "A Snow Cannon Turret aims at a target instead. Sneak and right click a block to select it");
        add("ropeways.ponder.snow_cannon.text_6", "Then place the turret: the arc shows where the snow will fly");
        add("ropeways.ponder.snow_cannon.text_7", "It turns towards the target and spreads snow around it, as long as its rotation is fast enough to reach it");
        add("ropeways.ponder.snow_cannon.text_8", "Right click an existing turret while holding a turret with a new target to aim it again");

        add("ropeways.ponder.sheave_guiding.header", "Guiding cables with Sheaves");
        add("ropeways.ponder.sheave_guiding.text_1", "The first Sheave after a Bullwheel must be at the same height");
        add("ropeways.ponder.sheave_guiding.text_2", "From here, the cable can climb freely");
        add("ropeways.ponder.sheave_guiding.text_3", "Sheaves can also bend the cable sideways");
        add("ropeways.ponder.sheave_guiding.text_4", "Right-click a Sheave while holding another Sheave...");
        add("ropeways.ponder.sheave_guiding.text_5", "...then right-click the Sheave where the curve should end");
        add("ropeways.ponder.sheave_guiding.text_6", "The Sheaves in between are added automatically, forming a smooth curve");
        add("ropeways.ponder.sheave_guiding.text_7", "Metal Girders in the other hand build a girder support along the curve");
        add("ropeways.ponder.cable_car_printer.header", "Filling a line with the Cable Car Printer");
        add("ropeways.ponder.cable_car_printer.text_1", "The Cable Car Printer fills a whole line with contraptions");
        add("ropeways.ponder.cable_car_printer.text_2", "Its lights turn on once it is placed correctly");
        add("ropeways.ponder.cable_car_printer.text_3", "Assemble one contraption on the line");
        add("ropeways.ponder.cable_car_printer.text_4", "When it passes through the printer, it becomes the model for the copies");
        add("ropeways.ponder.cable_car_printer.text_5", "The value box sets how many contraptions the line should have");
        add("ropeways.ponder.cable_car_printer.text_6", "Each copy is built with the materials found in adjacent inventories");
        add("ropeways.ponder.cable_car_printer.text_7", "New contraptions leave the printer as soon as there is room for them on the cable");
        add("ropeways.ponder.cable_car_printer.text_8", "Lowering the number takes extra contraptions apart as they pass, returning their materials");
        add("ropeways.ponder.cable_grip.header", "Carrying structures with Cable Grips");
        add("ropeways.ponder.cable_grip.text_1", "Cable Grips hang structures from a cable");
        add("ropeways.ponder.cable_grip.text_2", "Use Super Glue to attach blocks to the Grip");
        add("ropeways.ponder.cable_grip.text_3", "Sneak and right-click the Grip to clamp it onto the cable");
        add("ropeways.ponder.cable_grip.text_4", "When the cable moves, the contraption travels along with it");
        add("ropeways.ponder.cable_grip.text_5", "Contraptions slow down while passing through a Bullwheel station");
        add("ropeways.ponder.cable_grip.text_6", "The station speed can be changed in the Bullwheel settings, opened with a Wrench");
        add("ropeways.ponder.cable_grip.text_7", "Contraptions added to the same cable spread out evenly along it on their own");
        add("ropeways.ponder.cable_grip.text_8", "Sneak and right-click the Grip again to set the structure back down");
        add("ropeways.ponder.cable_grip.text_9", "With Create: Aeronautics installed, the value box on the Grip chooses between a regular contraption and a physics contraption");
        add("ropeways.ponder.bullwheel_rotation.header", "Transmitting rotation with Bullwheels");
        add("ropeways.ponder.bullwheel_rotation.text_1", "Bullwheels can transfer rotation through cables");
        add("ropeways.ponder.bullwheel_rotation.text_2", "Bullwheels must be at the same height");
        add("ropeways.ponder.bullwheel_rotation.text_3", "Rotation will be transmitted to the other Bullwheel");
        add("ropeways.ponder.bullwheel_rotation.text_4", "Connections can also be diagonal");
        add("ropeways.ponder.bullwheel_rotation.text_5", "A single circuit can connect more than two Bullwheels");
        add("ropeways.ponder.bullwheel_rotation.text_6", "Every Bullwheel in the circuit receives the rotation...");
        add("ropeways.ponder.bullwheel_rotation.text_7", "...and the stress capacity of the source is shared between them");
        add("ropeways.ponder.bullwheel_rotation.text_8", "Using a Wrench on a Bullwheel opens its settings, like the thickness of the whole cable");
        add("ropeways.ponder.bullwheel_rotation.text_9", "Sneak-click a Bullwheel with a Wrench to remove one of its cables");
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
        addPrefixed("sheave_curve.not_enough_girders", "Not holding enough metal girders");
        addPrefixed("sheave_curve.already_connected", "Sheaves are already connected");
        addPrefixed("sheave_curve.target_full", "Cannot add more connections to that Sheave");
        addPrefixed("sheave_curve.no_connection", "Cannot connect, the cable would branch off");

        addPrefixed("sheave_support.second_point", "Select the block holding the girder arm");
        addPrefixed("sheave_support.selection_cleared", "Selection Cleared");
        addPrefixed("sheave_support.valid_connection", "Can Connect ✔");
        addPrefixed("sheave_support.original_missing", "Original block removed, Sneak-click to reset");
        addPrefixed("sheave_support.invalid_target", "Cannot hold a girder arm on this block");
        addPrefixed("sheave_support.cannot_add_more_connections", "Cannot add more girder arms to this Sheave");
        addPrefixed("sheave_support.already_connected", "Already connected to this block");
        addPrefixed("sheave_support.too_far", "Too far away");
        addPrefixed("sheave_support.not_enough", "Not holding enough metal girders");
        addPrefixed("sheave_support.removed", "Girder arm removed");

        addPrefixed("configuration.carriers", "Contraptions");
        addPrefixed("configuration.max_swing_angle", "Max swing angle (sub-levels)");
        addPrefixed("configuration.swing_damping", "Swing damping (sub-levels)");
        addPrefixed("configuration.swing_stiffness", "Upright pull (sub-levels)");
        addPrefixed("configuration.grip_reach", "Cable Grip reach");
        addPrefixed("configuration.seat_auto_release", "Iron Seats release players at the next station");
        addPrefixed("configuration.carrier_spacing", "Spacing between contraptions");
        addPrefixed("command.no_wheel", "No Bullwheel or Sheave there");
        addPrefixed("command.no_circuit", "That wheel is not part of a closed cable circuit, try /ropeways rebuild");
        addPrefixed("command.rebuild.open", "The cable does not form a closed loop from that wheel");
        addPrefixed("command.rebuild.invalid", "The loop cannot become a circuit, it needs at least one Bullwheel");
        addPrefixed("command.rebuild.no_room", "The circuit cannot be rebuilt, its contraptions would not fit");
        addPrefixed("command.rebuild.success", "Circuit ready: %s wheels, %s blocks of cable");
        addPrefixed("command.populate.no_model", "No contraption to copy: give the position of a Cable Grip hanging on the cable, or assemble one first");
        addPrefixed("command.populate.not_empty", "The circuit must hold only the contraption to copy");
        addPrefixed("command.populate.not_a_grip", "The model position must be a Cable Grip");
        addPrefixed("command.populate.other_circuit", "The model hangs on a different cable");
        addPrefixed("command.populate.too_many", "%s contraptions do not fit: %s");
        addPrefixed("command.populate.success", "The circuit now holds %s contraptions");
        addPrefixed("command.clear.success", "Removed %s contraptions from the circuit");
        addPrefixed("configuration.cables", "Cables");
        addPrefixed("configuration.max_cable_span", "Max cable span");
        addPrefixed("configuration.max_slip", "Even spacing glide speed");
        addPrefixed("configuration.speed_tolerance", "Driver speed tolerance");
        addPrefixed("configuration.double_cable_mismatch", "Double cable length tolerance");
        addPrefixed("configuration.blocks_per_cable", "Blocks per Cable");
        addPrefixed("configuration.max_wheels", "Max wheels per circuit");
        addPrefixed("configuration.sync_interval", "Circuit sync interval");
        addPrefixed("configuration.stations", "Stations");
        addPrefixed("configuration.min_station_speed", "Min station speed");
        addPrefixed("configuration.max_station_speed", "Max station speed");
        addPrefixed("configuration.default_station_speed", "Default station speed");
        addPrefixed("configuration.station_ramp", "Station slow-down length");
        addPrefixed("configuration.curves", "Sheave curves");
        addPrefixed("configuration.max_curve_length", "Max curve length");
        addPrefixed("configuration.max_curve_deflection", "Max turn per sheave");
        addPrefixed("configuration.max_curve_grade", "Max curve slope");
        addPrefixed("configuration.curves_per_sheave", "Curves per sheave");
        addPrefixed("configuration.supports", "Sheave girder arms");
        addPrefixed("configuration.max_support_length", "Max girder arm length");
        addPrefixed("configuration.supports_per_sheave", "Girder arms per sheave");
        addPrefixed("configuration.controls", "Cable Car Controls");
        addPrefixed("configuration.controls_pulse", "Button pulse length");
        addPrefixed("configuration.snow", "Snow");
        addPrefixed("configuration.snow_cannon_range", "Snow Cannon range");
        addPrefixed("configuration.snow_cannon_water_per_shot", "Water per shot");
        addPrefixed("configuration.snow_cannon_tank", "Snow Cannon tank");
        addPrefixed("configuration.snow_melting_temperature", "Melting temperature");
        addPrefixed("configuration.rendering", "Rendering");
        addPrefixed("configuration.cable_view_distance", "Cable view distance");
        addPrefixed("configuration.sheave_wobble_range", "Sheave wobble range");
        addPrefixed("configuration.sheave_wobble_decay", "Sheave wobble decay");
        addPrefixed("configuration.snow_particles", "Snow Cannon particles");
        addPrefixed("configuration.stress", "Stress impact");
        addPrefixed("configuration.bullwheel_stress", "Bullwheel");
        addPrefixed("configuration.snow_cannon_stress", "Snow Cannon");
        addPrefixed("configuration.snow_cannon_turret_stress", "Snow Cannon Turret");
        addPrefixed("assembly.no_rope", "Every Cable Grip must be right under a cable");
        addPrefixed("assembly.too_many_grips", "A contraption can have at most two Cable Grips");
        addPrefixed("assembly.ropes_not_parallel", "The two cables must be parallel loops of the same length");
        addPrefixed("assembly.too_close", "Too close to another contraption on this cable");
        addPrefixed("assembly.rope_full", "No room on this cable for another contraption");
        addPrefixed("disassembly.out_of_world", "The contraption is outside the world height");
        addPrefixed("disassembly.too_fast", "Moving too fast to set the contraption down");
        addPrefixed("disassembly.mid_air", "Too far from the ground to set the contraption down");
        addPrefixed("disassembly.not_aligned", "The contraption could not straighten up in time");
        addPrefixed("assembly.second_rope", "This cable is the second cable of a double ropeway: use both cables");
    }
}
