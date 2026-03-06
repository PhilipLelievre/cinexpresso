package ca.cinexpresso.importer.core;

import java.util.logging.*;

// Log : utilitaire centralisé de logging pour l’application.
//
// Rôle :
//	- Fournit une API simple et cohérente (debug, info, warn, error).
//	- Centralise la configuration du logger Java (java.util.logging).
//
// Objectif :
//	- Éviter la configuration répétée de Logger dans chaque classe.
//	- Uniformiser le format des logs dans tout le projet.
//	- Simplifier l’usage via des méthodes statiques.

public final class Log {

	// Logger unique pour l’application (namespace "cinexpresso").
	// Utilise java.util.logging comme backend.
    private static final Logger LOGGER = Logger.getLogger("cinexpresso");

    // Bloc d’initialisation statique :
    // - Désactive les handlers par défaut.
    // - Configure un ConsoleHandler personnalisé.
    // - Définit un format compact :
    //   [YYYY-MM-DD HH:MM:SS] [LEVEL  ] message
    // - Niveau global fixé à ALL (contrôlé par Level).
    static {
        LOGGER.setUseParentHandlers(false);

        ConsoleHandler handler = new ConsoleHandler();
        handler.setLevel(Level.ALL);
        handler.setFormatter(new SimpleFormatter() {
            @Override
            public synchronized String format(LogRecord record) {
                return String.format(
                        "[%1$tF %1$tT] [%2$-7s] %3$s %n",
                        record.getMillis(),
                        record.getLevel().getName(),
                        record.getMessage()
                );
            }
        });

        LOGGER.addHandler(handler);
        LOGGER.setLevel(Level.ALL);
    }

    private Log() {}

    public static void debug(String msg, Object... args) {
        if (LOGGER.isLoggable(Level.FINE)) {
            LOGGER.fine(String.format(msg, args));
        }
    }

    public static void info(String msg, Object... args) {
        LOGGER.info(String.format(msg, args));
    }

    public static void warn(String msg, Object... args) {
        LOGGER.warning(String.format(msg, args));
    }

    public static void error(String msg, Object... args) {
        LOGGER.severe(String.format(msg, args));
    }
}
