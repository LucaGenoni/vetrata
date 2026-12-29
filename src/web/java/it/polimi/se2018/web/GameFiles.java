package it.polimi.se2018.web;

import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCardLoader;
import org.teavm.extension.spi.resources.ResourcesPolicy;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Tells the compiler which resources to put in the program.
 */
public class GameFiles implements ResourcesPolicy {

    @Override
    public String[] supplyResources(Collection<? extends String> classes) {
        List<String> files = new ArrayList<>(WindowPatternCardLoader.files());
        files.add("configurations/gameroom_configuration.properties");
        return files.toArray(String[]::new);
    }
}
