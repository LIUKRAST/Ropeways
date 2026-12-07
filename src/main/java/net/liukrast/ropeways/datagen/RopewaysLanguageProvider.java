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

        addPrefixed("rope.selected", "Rope attached, now use the Rope on the next wheel. Sneak-click in the air to cancel");
        addPrefixed("rope.cancelled", "Rope placement cancelled");
        addPrefixed("rope.linked", "Wheels linked. Close the loop through a Bullwheel to run it");
        addPrefixed("rope.removed", "Rope removed");
        addPrefixed("rope.no_free_end", "Every end of the rope on this wheel is already used");
        addPrefixed("rope.no_connection", "These wheels can't be linked: the rope would branch off");
        addPrefixed("rope.too_long", "Span too long");
        addPrefixed("rope.bullwheel_axis", "Bullwheels facing different directions can't share a rope");
        addPrefixed("rope.not_enough", "This span needs %s Ropes");
        addPrefixed("rope.cost", "Uses %s Ropes");
        addPrefixed("rope.circuit_closed", "Circuit closed: %s wheels, %s blocks of rope");
        addPrefixed("rope.size", "Rope thickness: %s px");

        addPrefixed("assembly.no_rope", "Every Rope Grip must be right under a rope");
        addPrefixed("assembly.too_many_grips", "A carrier can have at most two Rope Grips");
        addPrefixed("assembly.ropes_not_parallel", "The two ropes must be parallel loops of the same length");
        addPrefixed("assembly.too_close", "Too close to another carrier on this rope");
        addPrefixed("assembly.rope_full", "No room on this rope for another carrier");
        addPrefixed("assembly.second_rope", "This rope is the second rope of a double ropeway: use both ropes");
    }
}
