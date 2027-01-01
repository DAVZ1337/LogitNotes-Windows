package com.logitnotes.desktop.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

enum class Language(val code: String, val label: String) {
    ES("es", "Español"), EN("en", "English"), FR("fr", "Français"),
    DE("de", "Deutsch"), PT("pt", "Português"), IT("it", "Italiano");

    companion object {
        /** An empty or unknown code means the language of Windows, or English if it is not available. */
        fun from(code: String): Language =
            entries.firstOrNull { it.code == code }
                ?: entries.firstOrNull { it.code == Locale.getDefault().language }
                ?: EN
    }
}

var currentLanguage by mutableStateOf(Language.from(""))

/** Texts in the order of [Language]. */
enum class S(private vararg val texts: String) {
    NEW_VAULT("Crea tu bóveda", "Create your vault", "Créez votre coffre", "Tresor erstellen", "Crie o seu cofre", "Crea la tua cassaforte"),
    SETUP_HINT("Elige una contraseña de al menos 8 caracteres. Si la olvidas, nadie podrá recuperar tus notas.", "Choose a password of at least 8 characters. If you forget it, nobody can recover your notes.", "Choisissez un mot de passe d'au moins 8 caractères. Si vous l'oubliez, personne ne pourra récupérer vos notes.", "Wähle ein Passwort mit mindestens 8 Zeichen. Wenn du es vergisst, kann niemand deine Notizen wiederherstellen.", "Escolha uma palavra-passe com pelo menos 8 caracteres. Se a esquecer, ninguém poderá recuperar as suas notas.", "Scegli una password di almeno 8 caratteri. Se la dimentichi, nessuno potrà recuperare le tue note."),
    WELCOME_BACK("Bóveda bloqueada", "Vault locked", "Coffre verrouillé", "Tresor gesperrt", "Cofre bloqueado", "Cassaforte bloccata"),
    PASSWORD("Contraseña", "Password", "Mot de passe", "Passwort", "Palavra-passe", "Password"),
    REPEAT_PASSWORD("Repite la contraseña", "Repeat password", "Répétez le mot de passe", "Passwort wiederholen", "Repita a palavra-passe", "Ripeti la password"),
    CREATE("Crear", "Create", "Créer", "Erstellen", "Criar", "Crea"),
    UNLOCK("Desbloquear", "Unlock", "Déverrouiller", "Entsperren", "Desbloquear", "Sblocca"),
    WRONG_PASSWORD("Contraseña incorrecta", "Wrong password", "Mot de passe incorrect", "Falsches Passwort", "Palavra-passe incorreta", "Password errata"),
    FORGOT_PASSWORD("He olvidado mi contraseña", "I forgot my password", "J'ai oublié mon mot de passe", "Ich habe mein Passwort vergessen", "Esqueci-me da palavra-passe", "Ho dimenticato la password"),
    ERASE_VAULT_HINT("Las notas están cifradas y sin la contraseña nadie puede abrirlas. Puedes borrar esta bóveda y crear otra con una contraseña nueva. No se puede deshacer.\n\nLos archivos que hayas exportado no se borran. Si tienes una copia cifrada, podrás abrirla después con su contraseña.", "The notes are encrypted and nobody can open them without the password. You can erase this vault and create another with a new password. This cannot be undone.\n\nFiles you exported are not erased. If you have an encrypted backup, you can open it afterwards with its password.", "Les notes sont chiffrées et personne ne peut les ouvrir sans le mot de passe. Vous pouvez effacer ce coffre et en créer un autre avec un nouveau mot de passe. Cette action est irréversible.\n\nLes fichiers que vous avez exportés ne sont pas effacés. Si vous avez une sauvegarde chiffrée, vous pourrez l'ouvrir ensuite avec son mot de passe.", "Die Notizen sind verschlüsselt und ohne Passwort kann sie niemand öffnen. Du kannst diesen Tresor löschen und einen neuen mit einem neuen Passwort erstellen. Das kann nicht rückgängig gemacht werden.\n\nExportierte Dateien werden nicht gelöscht. Ein verschlüsseltes Backup kannst du danach mit seinem Passwort öffnen.", "As notas estão encriptadas e ninguém as pode abrir sem a palavra-passe. Pode apagar este cofre e criar outro com uma nova palavra-passe. Esta ação não pode ser desfeita.\n\nOs ficheiros que exportou não são apagados. Se tiver uma cópia encriptada, poderá abri-la depois com a palavra-passe dela.", "Le note sono cifrate e nessuno può aprirle senza la password. Puoi cancellare questa cassaforte e crearne un'altra con una nuova password. Questa azione non può essere annullata.\n\nI file esportati non vengono cancellati. Se hai un backup cifrato, potrai aprirlo dopo con la sua password."),
    ERASE_VAULT_CONFIRM("Entiendo que perderé todas las notas de esta bóveda", "I understand that I will lose all the notes in this vault", "Je comprends que je perdrai toutes les notes de ce coffre", "Ich verstehe, dass ich alle Notizen in diesem Tresor verliere", "Compreendo que vou perder todas as notas deste cofre", "Capisco che perderò tutte le note di questa cassaforte"),
    ERASE_VAULT("Borrar y empezar de cero", "Erase and start over", "Effacer et recommencer", "Löschen und neu beginnen", "Apagar e começar de novo", "Cancella e ricomincia"),
    PASSWORD_SHORT("Usa al menos 8 caracteres", "Use at least 8 characters", "Utilisez au moins 8 caractères", "Mindestens 8 Zeichen verwenden", "Use pelo menos 8 caracteres", "Usa almeno 8 caratteri"),
    PASSWORD_MISMATCH("Las contraseñas no coinciden", "Passwords do not match", "Les mots de passe ne correspondent pas", "Passwörter stimmen nicht überein", "As palavras-passe não coincidem", "Le password non corrispondono"),
    SHOW_PASSWORD("Mostrar contraseña", "Show password", "Afficher le mot de passe", "Passwort anzeigen", "Mostrar palavra-passe", "Mostra password"),
    ALL_NOTES("Todas las notas", "All notes", "Toutes les notes", "Alle Notizen", "Todas as notas", "Tutte le note"),
    PINNED("Fijadas", "Pinned", "Épinglées", "Angeheftet", "Fixadas", "Fissate"),
    TRASH("Papelera", "Trash", "Corbeille", "Papierkorb", "Lixo", "Cestino"),
    FOLDERS("Carpetas", "Folders", "Dossiers", "Ordner", "Pastas", "Cartelle"),
    TAGS("Etiquetas", "Tags", "Étiquettes", "Tags", "Etiquetas", "Etichette"),
    NEW_FOLDER("Nueva carpeta", "New folder", "Nouveau dossier", "Neuer Ordner", "Nova pasta", "Nuova cartella"),
    RENAME("Renombrar", "Rename", "Renommer", "Umbenennen", "Mudar o nome", "Rinomina"),
    DELETE_FOLDER("Eliminar carpeta (conserva las notas)", "Delete folder (keeps its notes)", "Supprimer le dossier (garde les notes)", "Ordner löschen (Notizen bleiben)", "Eliminar pasta (mantém as notas)", "Elimina cartella (mantiene le note)"),
    NAME("Nombre", "Name", "Nom", "Name", "Nome", "Nome"),
    NEW_NOTE("Nueva nota", "New note", "Nouvelle note", "Neue Notiz", "Nova nota", "Nuova nota"),
    SEARCH("Buscar", "Search", "Rechercher", "Suchen", "Procurar", "Cerca"),
    CLEAR("Borrar búsqueda", "Clear search", "Effacer la recherche", "Suche löschen", "Limpar pesquisa", "Cancella ricerca"),
    NO_NOTES("No hay notas aquí", "No notes here", "Aucune note ici", "Keine Notizen", "Não há notas aqui", "Nessuna nota qui"),
    NO_RESULTS("Sin resultados", "No results", "Aucun résultat", "Keine Ergebnisse", "Sem resultados", "Nessun risultato"),
    PICK_NOTE("Elige una nota o crea una con Ctrl+N", "Pick a note or create one with Ctrl+N", "Choisissez une note ou créez-en une avec Ctrl+N", "Wähle eine Notiz oder erstelle eine mit Strg+N", "Escolha uma nota ou crie uma com Ctrl+N", "Scegli una nota o creane una con Ctrl+N"),
    UNTITLED("Sin título", "Untitled", "Sans titre", "Ohne Titel", "Sem título", "Senza titolo"),
    TITLE("Título", "Title", "Titre", "Titel", "Título", "Titolo"),
    WRITE_HERE("Escribe en Markdown…", "Write in Markdown…", "Écrivez en Markdown…", "In Markdown schreiben…", "Escreva em Markdown…", "Scrivi in Markdown…"),
    ADD_TAG("Añadir etiqueta", "Add tag", "Ajouter une étiquette", "Tag hinzufügen", "Adicionar etiqueta", "Aggiungi etichetta"),
    REMOVE("Quitar", "Remove", "Retirer", "Entfernen", "Remover", "Rimuovi"),
    MOVE_TO_TRASH("Mover a la papelera", "Move to trash", "Mettre à la corbeille", "In den Papierkorb", "Mover para o lixo", "Sposta nel cestino"),
    RESTORE("Restaurar", "Restore", "Restaurer", "Wiederherstellen", "Restaurar", "Ripristina"),
    DELETE_FOREVER("Eliminar para siempre", "Delete forever", "Supprimer définitivement", "Endgültig löschen", "Eliminar para sempre", "Elimina per sempre"),
    EMPTY_TRASH("Vaciar papelera", "Empty trash", "Vider la corbeille", "Papierkorb leeren", "Esvaziar lixo", "Svuota cestino"),
    CANNOT_UNDO("Esta acción no se puede deshacer.", "This cannot be undone.", "Cette action est irréversible.", "Das kann nicht rückgängig gemacht werden.", "Esta ação não pode ser desfeita.", "Questa azione non può essere annullata."),
    PIN("Fijar", "Pin", "Épingler", "Anheften", "Fixar", "Fissa"),
    UNPIN("Dejar de fijar", "Unpin", "Désépingler", "Lösen", "Desafixar", "Non fissare"),
    BOLD("Negrita (Ctrl+B)", "Bold (Ctrl+B)", "Gras (Ctrl+B)", "Fett (Strg+B)", "Negrito (Ctrl+B)", "Grassetto (Ctrl+B)"),
    ITALIC("Cursiva (Ctrl+I)", "Italic (Ctrl+I)", "Italique (Ctrl+I)", "Kursiv (Strg+I)", "Itálico (Ctrl+I)", "Corsivo (Ctrl+I)"),
    HEADING("Encabezado", "Heading", "Titre", "Überschrift", "Cabeçalho", "Intestazione"),
    LIST("Lista", "List", "Liste", "Liste", "Lista", "Elenco"),
    CHECKLIST("Lista de tareas", "Checklist", "Liste de tâches", "Checkliste", "Lista de tarefas", "Lista di attività"),
    QUOTE("Cita", "Quote", "Citation", "Zitat", "Citação", "Citazione"),
    CODE("Código", "Code", "Code", "Code", "Código", "Codice"),
    ATTACH("Adjuntar archivo", "Attach file", "Joindre un fichier", "Datei anhängen", "Anexar ficheiro", "Allega file"),
    SAVE_AS("Guardar como…", "Save as…", "Enregistrer sous…", "Speichern unter…", "Guardar como…", "Salva con nome…"),
    CHANGE_VIEW("Cambiar vista (Ctrl+E)", "Change view (Ctrl+E)", "Changer de vue (Ctrl+E)", "Ansicht wechseln (Strg+E)", "Mudar vista (Ctrl+E)", "Cambia vista (Ctrl+E)"),
    GRAPH("Grafo", "Graph", "Graphe", "Graph", "Grafo", "Grafo"),
    GRAPH_OF("Conexiones de %s", "Connections of %s", "Connexions de %s", "Verbindungen von %s", "Ligações de %s", "Collegamenti di %s"),
    GRAPH_SIZE("Grafo con %d notas y %d conexiones", "Graph with %d notes and %d connections", "Graphe avec %d notes et %d connexions", "Graph mit %d Notizen und %d Verbindungen", "Grafo com %d notas e %d ligações", "Grafo con %d note e %d collegamenti"),
    WHOLE_VAULT("Ver toda la bóveda", "Show the whole vault", "Voir tout le coffre", "Ganzen Tresor zeigen", "Ver todo o cofre", "Mostra tutta la cassaforte"),
    CONNECTIONS("Ver conexiones", "Show connections", "Voir les connexions", "Verbindungen zeigen", "Ver ligações", "Mostra collegamenti"),
    LINK_NOTE("Enlazar otra nota", "Link another note", "Lier une autre note", "Andere Notiz verknüpfen", "Ligar outra nota", "Collega un'altra nota"),
    FIND_NOTE("Buscar una nota", "Find a note", "Chercher une note", "Notiz suchen", "Procurar uma nota", "Cerca una nota"),
    ZOOM_IN("Acercar", "Zoom in", "Zoom avant", "Vergrößern", "Aproximar", "Ingrandisci"),
    ZOOM_OUT("Alejar", "Zoom out", "Zoom arrière", "Verkleinern", "Afastar", "Riduci"),
    SHOW_ALL("Ver todo", "Show all", "Tout afficher", "Alles zeigen", "Ver tudo", "Mostra tutto"),
    LOOSE_NOTES("Sin conexiones: %d", "Not connected: %d", "Sans connexion : %d", "Ohne Verbindung: %d", "Sem ligações: %d", "Senza collegamenti: %d"),
    MISSING_NOTES("Sin crear: %d (pulsa para crearla)", "Not created: %d (click to create)", "À créer : %d (cliquez pour créer)", "Nicht erstellt: %d (zum Erstellen klicken)", "Por criar: %d (clique para criar)", "Da creare: %d (clicca per creare)"),
    LOCK("Bloquear (Ctrl+L)", "Lock (Ctrl+L)", "Verrouiller (Ctrl+L)", "Sperren (Strg+L)", "Bloquear (Ctrl+L)", "Blocca (Ctrl+L)"),
    SETTINGS("Ajustes", "Settings", "Réglages", "Einstellungen", "Definições", "Impostazioni"),
    DARK_MODE("Modo oscuro", "Dark mode", "Mode sombre", "Dunkler Modus", "Modo escuro", "Modalità scura"),
    LANGUAGE("Idioma", "Language", "Langue", "Sprache", "Idioma", "Lingua"),
    AUTO_LOCK("Bloquear tras inactividad", "Lock when idle", "Verrouiller après inactivité", "Bei Inaktivität sperren", "Bloquear por inatividade", "Blocca per inattività"),
    MINUTES("%d min", "%d min", "%d min", "%d Min.", "%d min", "%d min"),
    NEVER("Nunca", "Never", "Jamais", "Nie", "Nunca", "Mai"),
    CHANGE_PASSWORD("Cambiar contraseña", "Change password", "Changer le mot de passe", "Passwort ändern", "Alterar palavra-passe", "Cambia password"),
    CURRENT_PASSWORD("Contraseña actual", "Current password", "Mot de passe actuel", "Aktuelles Passwort", "Palavra-passe atual", "Password attuale"),
    NEW_PASSWORD("Contraseña nueva", "New password", "Nouveau mot de passe", "Neues Passwort", "Nova palavra-passe", "Nuova password"),
    PASSWORD_CHANGED("Contraseña cambiada", "Password changed", "Mot de passe modifié", "Passwort geändert", "Palavra-passe alterada", "Password cambiata"),
    COPIES("Copias e importación", "Backups and import", "Sauvegardes et import", "Backups und Import", "Cópias e importação", "Backup e importazione"),
    EXPORT_BACKUP("Crear copia cifrada", "Create encrypted backup", "Créer une sauvegarde chiffrée", "Verschlüsseltes Backup erstellen", "Criar cópia encriptada", "Crea backup cifrato"),
    IMPORT_BACKUP("Abrir copia cifrada", "Open encrypted backup", "Ouvrir une sauvegarde chiffrée", "Verschlüsseltes Backup öffnen", "Abrir cópia encriptada", "Apri backup cifrato"),
    IMPORT_MARKDOWN("Importar notas (ZIP, .md o .txt)", "Import notes (ZIP, .md or .txt)", "Importer des notes (ZIP, .md ou .txt)", "Notizen importieren (ZIP, .md oder .txt)", "Importar notas (ZIP, .md ou .txt)", "Importa note (ZIP, .md o .txt)"),
    EXPORT_MARKDOWN("Exportar a .md (sin cifrar)", "Export to .md (not encrypted)", "Exporter en .md (non chiffré)", "Als .md exportieren (unverschlüsselt)", "Exportar para .md (sem encriptação)", "Esporta in .md (non cifrato)"),
    BACKUP_PASSWORD("Contraseña de la copia", "Backup password", "Mot de passe de la sauvegarde", "Backup-Passwort", "Palavra-passe da cópia", "Password del backup"),
    EXPORT_DONE("Archivo guardado", "File saved", "Fichier enregistré", "Datei gespeichert", "Ficheiro guardado", "File salvato"),
    IMPORT_DONE("Importación terminada: %d nuevas, %d actualizadas", "Import finished: %d new, %d updated", "Import terminé : %d nouvelles, %d mises à jour", "Import fertig: %d neu, %d aktualisiert", "Importação concluída: %d novas, %d atualizadas", "Importazione terminata: %d nuove, %d aggiornate"),
    IMPORT_SKIPPED("Archivos dañados o demasiado grandes: %d", "Damaged or too large files: %d", "Fichiers endommagés ou trop volumineux : %d", "Beschädigte oder zu große Dateien: %d", "Ficheiros danificados ou demasiado grandes: %d", "File danneggiati o troppo grandi: %d"),
    REPLACED_SUFFIX("(versión anterior)", "(previous version)", "(version précédente)", "(vorherige Version)", "(versão anterior)", "(versione precedente)"),
    IMPORTED_ATTACHMENTS("Adjuntos importados", "Imported attachments", "Pièces jointes importées", "Importierte Anhänge", "Anexos importados", "Allegati importati"),
    NOT_A_BACKUP("Ese archivo no es una copia de LogitNotes", "That file is not a LogitNotes backup", "Ce fichier n'est pas une sauvegarde LogitNotes", "Diese Datei ist kein LogitNotes-Backup", "Esse ficheiro não é uma cópia do LogitNotes", "Quel file non è un backup di LogitNotes"),
    ATTACHMENT_TOO_LARGE("El archivo supera el máximo de 100 MB", "The file is over the 100 MB limit", "Le fichier dépasse la limite de 100 Mo", "Die Datei überschreitet 100 MB", "O ficheiro excede o máximo de 100 MB", "Il file supera il limite di 100 MB"),
    UNREADABLE_NOTES("No se pudieron leer %d notas. Sus archivos siguen intactos.", "%d notes could not be read. Their files are untouched.", "%d notes n'ont pas pu être lues. Leurs fichiers sont intacts.", "%d Notizen konnten nicht gelesen werden. Ihre Dateien sind unverändert.", "Não foi possível ler %d notas. Os ficheiros continuam intactos.", "Impossibile leggere %d note. I file sono intatti."),
    SAVE_FAILED("No se pudo guardar. Se volverá a intentar; no cierres la app.", "Could not save. It will retry; do not close the app.", "Échec de l'enregistrement. Nouvel essai en cours ; ne fermez pas l'app.", "Speichern fehlgeschlagen. Neuer Versuch folgt; App nicht schließen.", "Não foi possível guardar. Será tentado de novo; não feche a app.", "Salvataggio non riuscito. Si riproverà; non chiudere l'app."),
    CLOSE_ANYWAY("Hay cambios sin guardar. ¿Cerrar y perderlos?", "There are unsaved changes. Close and lose them?", "Des modifications ne sont pas enregistrées. Fermer et les perdre ?", "Es gibt ungespeicherte Änderungen. Schließen und verwerfen?", "Há alterações por guardar. Fechar e perdê-las?", "Ci sono modifiche non salvate. Chiudere e perderle?"),
    OPERATION_FAILED("No se pudo completar: %s", "Could not complete: %s", "Échec de l'opération : %s", "Fehlgeschlagen: %s", "Não foi possível concluir: %s", "Operazione non riuscita: %s"),
    ALREADY_OPEN("LogitNotes ya está abierto.", "LogitNotes is already open.", "LogitNotes est déjà ouvert.", "LogitNotes ist bereits geöffnet.", "O LogitNotes já está aberto.", "LogitNotes è già aperto."),
    AI("Conectar una IA", "Connect an AI", "Connecter une IA", "Eine KI verbinden", "Ligar uma IA", "Collega un'IA"),
    AI_ALLOW("Permitir que una IA lea mis notas", "Let an AI read my notes", "Autoriser une IA à lire mes notes", "Einer KI das Lesen meiner Notizen erlauben", "Permitir que uma IA leia as minhas notas", "Consenti a un'IA di leggere le mie note"),
    AI_PRIVACY("Solo puede leer, y solo con LogitNotes abierto y desbloqueado. LogitNotes no envía nada a internet, pero lo que lea una IA en la nube, como Claude, llegará a la empresa que la ofrece.", "It can only read, and only while LogitNotes is open and unlocked. LogitNotes sends nothing to the internet, but what a cloud AI such as Claude reads will reach the company behind it.", "Elle peut seulement lire, et seulement quand LogitNotes est ouvert et déverrouillé. LogitNotes n'envoie rien sur Internet, mais ce que lit une IA dans le cloud, comme Claude, parviendra à l'entreprise qui la propose.", "Sie kann nur lesen, und nur solange LogitNotes geöffnet und entsperrt ist. LogitNotes sendet nichts ins Internet, aber was eine Cloud-KI wie Claude liest, erreicht deren Anbieter.", "Só pode ler, e só com o LogitNotes aberto e desbloqueado. O LogitNotes não envia nada para a internet, mas o que uma IA na nuvem, como o Claude, ler chegará à empresa que a oferece.", "Può solo leggere, e solo con LogitNotes aperto e sbloccato. LogitNotes non invia nulla a Internet, ma ciò che legge un'IA nel cloud, come Claude, arriverà all'azienda che la offre."),
    AI_FOLDERS("Carpetas que puede leer", "Folders it can read", "Dossiers qu'elle peut lire", "Ordner, die sie lesen darf", "Pastas que pode ler", "Cartelle che può leggere"),
    AI_CONNECT("Conectar con Claude", "Connect to Claude", "Connecter à Claude", "Mit Claude verbinden", "Ligar ao Claude", "Collega a Claude"),
    AI_CONNECTED("Listo. Cierra Claude del todo y vuelve a abrirlo.", "Done. Quit Claude completely and open it again.", "C'est fait. Quittez complètement Claude et rouvrez-le.", "Fertig. Beende Claude vollständig und öffne es erneut.", "Pronto. Feche o Claude por completo e volte a abri-lo.", "Fatto. Chiudi completamente Claude e riaprilo."),
    AI_NO_CLAUDE("No se ha encontrado Claude en este PC. Instálalo y ábrelo una vez.", "Claude was not found on this PC. Install it and open it once.", "Claude est introuvable sur ce PC. Installez-le et ouvrez-le une fois.", "Claude wurde auf diesem PC nicht gefunden. Installiere es und öffne es einmal.", "O Claude não foi encontrado neste PC. Instale-o e abra-o uma vez.", "Claude non è stato trovato su questo PC. Installalo e aprilo una volta."),
    AI_COPY("Copiar configuración para otra IA", "Copy settings for another AI", "Copier la configuration pour une autre IA", "Konfiguration für eine andere KI kopieren", "Copiar configuração para outra IA", "Copia la configurazione per un'altra IA"),
    AI_COPIED("Copiado. Pégalo en la configuración MCP de la otra app.", "Copied. Paste it in the MCP settings of the other app.", "Copié. Collez-le dans la configuration MCP de l'autre app.", "Kopiert. Füge es in die MCP-Einstellungen der anderen App ein.", "Copiado. Cole-o na configuração MCP da outra app.", "Copiato. Incollalo nelle impostazioni MCP dell'altra app."),
    AI_READS("Lo último que ha leído", "What it read last", "Ses dernières lectures", "Zuletzt gelesen", "O que leu por último", "Ultime letture"),
    AI_NO_READS("Todavía nada", "Nothing yet", "Rien pour l'instant", "Noch nichts", "Ainda nada", "Ancora niente"),
    AI_LISTED("Lista de notas", "List of notes", "Liste des notes", "Notizenliste", "Lista de notas", "Elenco delle note"),
    ACCEPT("Aceptar", "OK", "OK", "OK", "OK", "OK"),
    CANCEL("Cancelar", "Cancel", "Annuler", "Abbrechen", "Cancelar", "Annulla"),
    CLOSE("Cerrar", "Close", "Fermer", "Schließen", "Fechar", "Chiudi");

    operator fun invoke(vararg args: Any): String {
        val text = texts[currentLanguage.ordinal]
        return if (args.isEmpty()) text else text.format(*args)
    }
}
