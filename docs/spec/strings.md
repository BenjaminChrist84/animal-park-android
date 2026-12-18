# Child-facing texts for the first milestone

From the web app's `i18n/de.json` and `i18n/sv.json`. Put them into `values/strings.xml` (German, the default) and `values-sv/strings.xml` (Swedish); add a `values-de` copy only if needed. Resource names: replace `.` with `_` (e.g. `fox.task.plus` → `fox_task_plus`). `{name}` style placeholders become positional format args (`%1$s`, `%1$d`).

The app shows texts in the **profile's** language, not the device language. On the start screens before a profile is chosen, use the device-derived default (see core-rules.md).

| Key | German | Swedish |
| --- | --- | --- |
| app.title | Tierinsel | Djurön |
| profiles.whoIsPlaying | Wer spielt? | Vem spelar? |
| profiles.new | Neues Kind | Nytt barn |
| profiles.delete | Profil löschen | Ta bort profil |
| profiles.stars | {stars} Sterne (Android: `plurals`, one: {stars} Stern) | {stars} stjärnor (Android: `plurals`, one: {stars} stjärna) |
| title.start | Tippe zum Starten | Tryck för att börja |
| title.welcome | Willkommen auf der Tierinsel! | Välkommen till Djurön! |
| form.title | Neues Kind | Nytt barn |
| form.name | Wie heißt du? | Vad heter du? |
| form.age | Wie alt bist du? | Hur gammal är du? |
| form.avatar | Wer möchtest du sein? | Vem vill du vara? |
| form.language | Sprache | Språk |
| form.start | Los geht's! | Nu kör vi! |
| form.back | Zurück | Tillbaka |
| avatar.girl | Mädchen | Flicka |
| avatar.boy | Junge | Pojke |
| avatar.cat | Katze | Katt |
| avatar.fox | Fuchs | Räv |
| parentGate.title | Nur für Erwachsene | Bara för vuxna |
| parentGate.deleteProfile | Profil von {name} löschen? | Ta bort profilen för {name}? |
| parentGate.question | Was ist {a} × {b}? | Vad är {a} × {b}? |
| parentGate.confirm | Löschen | Ta bort |
| parentGate.cancel | Abbrechen | Avbryt |
| parentGate.wrong | Das stimmt leider nicht. | Det stämmer tyvärr inte. |
| hud.switchProfile | Profil wechseln | Byt profil |
| hud.language | Sprache wechseln | Byt språk |
| hud.sound | Ton an oder aus | Ljud på eller av |
| stand.fox.greeting | Hallo {name}! Ich bin der Fuchs. Willst du mit mir rechnen? | Hej {name}! Jag är räven. Vill du räkna med mig? |
| stand.play | Spielen | Spela |
| stand.repeat | Nochmal hören | Lyssna igen |
| stand.bye | Tschüss | Hej då |
| stand.comingSoon | Dieses Spiel kommt bald! | Det här spelet kommer snart! |
| game.progress | Aufgabe {current} von {total} | Uppgift {current} av {total} |
| game.correct | Richtig! | Rätt! |
| game.wrong | Das war {answer}. | Det var {answer}. |
| game.quit | Aufhören | Sluta |
| game.playAgain | Nochmal | En gång till |
| game.done | Fertig | Klar |
| fox.task.count | Wie viele siehst du? | Hur många ser du? |
| fox.task.plus | Was ist {a} plus {b}? | Vad är {a} plus {b}? |
| fox.task.minus | Was ist {a} minus {b}? | Vad är {a} minus {b}? |
| fox.task.times | Was ist {a} mal {b}? | Vad är {a} gånger {b}? |
| fox.task.divide | Was ist {a} geteilt durch {b}? | Vad är {a} delat med {b}? |
| fox.symbol.divide | : | / |
| result.perfect | Perfekt, {name}! Du bekommst einen Stern! | Perfekt, {name}! Du får en stjärna! |
| result.almost | Fast geschafft, nur ein Fehler! Versuch es nochmal. | Nästan, bara ett fel! Försök igen. |
| result.good | Gut gemacht! Mit etwas Übung schaffst du es ohne Fehler. | Bra jobbat! Med lite övning klarar du det utan fel. |
| result.keepGoing | Nicht schlimm! Wir üben zusammen weiter. | Ingen fara! Vi övar vidare tillsammans. |
| result.stars | {stars} von {total} Sternen | {stars} av {total} stjärnor |
| result.medal | Hurra! Du hast die {medal} gewonnen! | Hurra! Du har vunnit {medal}! |
| medals.title | Meine Medaillen | Mina medaljer |
| medals.hint | Tippe auf eine Medaille, dann trägt {name} sie. | Tryck på en medalj, så bär {name} den. |
| medals.wear | Anziehen | Ta på |
| medals.worn | Trägst du gerade | Du bär den nu |
| medals.missing | {stars} von {total} Sternen | {stars} av {total} stjärnor |
| medals.chosen | Jetzt trägst du die {medal}! | Nu bär du {medal}! |
| medal.fox | Fuchs-Medaille | rävmedaljen |
| medal.owl | Eulen-Medaille | ugglemedaljen |
| medal.octopus | Oktopus-Medaille | bläckfiskmedaljen |
| medal.bear | Bären-Medaille | björnmedaljen |
| medal.rooster | Hahn-Medaille | tuppmedaljen |
| medal.chameleon | Chamäleon-Medaille | kameleontmedaljen |
| medal.bee | Bienen-Medaille | binmedaljen |
| medal.rabbit | Hasen-Medaille | kaninmedaljen |
| medal.elephant | Elefanten-Medaille | elefantmedaljen |
| medal.parrot | Papageien-Medaille | papegojmedaljen |
| medal.frog | Frosch-Medaille | grodmedaljen |
| stand.elephant.greeting | Hallo {name}! Ich bin der Elefant. Ein Elefant vergisst nie etwas! Spielst du mit mir Merkspiele? | Hej {name}! Jag är elefanten. En elefant glömmer aldrig! Vill du spela minnesspel med mig? |
| stand.parrot.greeting | Hallo {name}! Ich bin der Papagei. Ich kann zwei Sprachen! Willst du mit mir Schwedisch lernen? | Hej {name}! Jag är papegojan. Jag kan två språk! Vill du lära dig tyska med mig? |
| stand.frog.greeting | Hallo {name}! Ich bin der Frosch. Quak! Hör gut zu und spiel meine Töne nach! | Hej {name}! Jag är grodan. Kvack! Lyssna noga och spela mina toner! |

Animal names (for stand signs, new): fox Fuchs/Räv, owl Eule/Uggla, octopus Oktopus/Bläckfisk, bear Bär/Björn, chameleon Chamäleon/Kameleont, bee Biene/Bi, rooster Hahn/Tupp, rabbit Hase/Kanin, elephant Elefant/Elefant, frog Frosch/Groda, parrot Papagei/Papegoja.

Avatar chooser (web d1b8655): `start.readAloud`, `profiles.switchAvatar` and all `avatars.*` keys, copied from the web's de.json/sv.json into `values/` and `values-sv/`. Android only: `avatars.starsLabel` and `avatars.medalsLabel` are `plurals` (one: "1 Stern"/"1 stjärna", "1 Medaille"/"1 medalj").
