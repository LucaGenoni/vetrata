package it.polimi.se2018.view.gui;

import java.io.IOException;

/**
 * A browser without a window, that keeps a page open for the program.
 */
@FunctionalInterface
interface HiddenBrowser {

    /**
     * @return what closes the page.
     * @throws IOException if there is no browser to use.
     */
    Page open(String url) throws IOException;

    /**
     * An open page.
     */
    interface Page extends AutoCloseable {
        @Override
        void close();
    }
}
