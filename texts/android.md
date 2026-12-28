# Texts of the IAT for Android

Only what this app has of its own: the name of its repository, and words the
iPhone app does not need. A shared text can be said in another way here, with
the reason.
The form of this file is described at the top of `scripts/texts.py`.

| name | English | Italiano |
|---|---|---|
| repository | iat-android | iat-android |
| back | Back | Indietro |
| stay | Go on with the test | Continua il test |
| deleteQuestion | Delete this session? | Eliminare questa sessione? |
| exportNothing | There is nothing to export. | Non c'è niente da esportare. |
| yes | Yes | Sì |
| no | No | No |

# Tests brought in from a file

| name | English | Italiano |
|---|---|---|
| yourTests | Your tests | I tuoi test |
| importTest | Import a test… | Importa un test… |
| importing | Reading the file… | Lettura del file… |
| imported | Test imported | Test importato |
| importedMessage | “{name}” is now the selected test. | «{name}» è ora il test selezionato. |
| rejected | This file can't be used | Questo file non può essere usato |
| moreProblems | …and {count} more. | …e altri {count}. |
| cannotRead | The file could not be read. | Non è stato possibile leggere il file. |
| cannotShare | The file could not be written. | Non è stato possibile scrivere il file. |
| studyQuestion | Apply the study's settings? | Applicare le impostazioni dello studio? |
| apply | Apply | Applica |
| notNow | Not now | Non ora |
| identifier | Identifier | Identificativo |
| version | Version | Versione |
| languages | Languages | Lingue |
| blocks | Blocks | Blocchi |
| trials | Trials | Prove |
| categories | Categories | Categorie |
| sources | Sources | Fonti |
| fingerprint | File fingerprint (SHA-256) | Impronta del file (SHA-256) |
| editTest | Edit this test | Modifica questo test |
| shareTest | Share the test file | Condividi il file del test |
| shareStudy | Share as a study file | Condividi come file di studio |
| removeTest | Remove this test | Rimuovi questo test |
| removeTestQuestion | Remove “{name}”? | Rimuovere «{name}»? |

## yourTestsFooter

### en

Write a test here, starting blank or from a copy, or import a definition or study file (JSON). Your tests stay on this device.

### it

Scrivi un test qui, partendo da zero o da una copia, oppure importa un file di definizione o di studio (JSON). I tuoi test restano su questo dispositivo.

## fingerprintFooter

### en

Saved with every session of this test, so the data can be traced to this exact file. It is what “shasum -a 256” prints for the file.

### it

Viene salvata con ogni sessione di questo test, così i dati si possono ricondurre esattamente a questo file. È ciò che «shasum -a 256» stampa per il file.

## shareStudyFooter

### en

A study file carries the test together with this device's research settings (show the score, first pairing), to set other devices up the same way.

### it

Un file di studio contiene il test insieme alle impostazioni di ricerca di questo dispositivo (mostrare il punteggio, primo abbinamento), per configurare allo stesso modo altri dispositivi.

## removeTestWarning

### en

Saved sessions are kept. The test can be imported again from its file.

### it

Le sessioni salvate vengono conservate. Il test può essere importato di nuovo dal suo file.

# The editor

| name | English | Italiano |
|---|---|---|
| newTest | New test… | Nuovo test… |
| standardTest | Standard IAT (two targets) | IAT standard (due target) |
| singleTargetTest | Single-Target IAT (one target) | IAT a target singolo (un target) |
| copies | Start from a copy | Partire da una copia |
| copyOf | Copy of {name} | Copia di {name} |
| copySuffix | (copy) | (copia) |
| newTestTitle | New test | Nuovo test |
| editTestTitle | Edit test | Modifica test |
| save | Save | Salva |
| saving | Saving the test… | Salvataggio del test… |
| name | Name | Nome |
| structure | {blocks} blocks, {trials} trials | {blocks} blocchi, {trials} prove |
| editedLanguage | Language being edited | Lingua in modifica |
| target | Target | Target |
| attribute | Attribute | Attributo |
| wordCount | {count} words | {count} parole |
| pictureCount | {count} pictures | {count} immagini |
| label | Label | Etichetta |
| words | Words | Parole |
| positiveScore | A positive score means | Un punteggio positivo indica |
| texts | Texts | Testi |
| startScreen | Start screen | Schermata iniziale |
| instructions | Instructions | Istruzioni |
| result | Result | Risultato |
| buttons | Buttons and labels | Pulsanti ed etichette |
| aboutFile | About the file | Informazioni sul file |
| licenceField | Licence, for example CC-BY-4.0 | Licenza, per esempio CC-BY-4.0 |
| sourcesField | Sources and credits | Fonti e riconoscimenti |
| check | Check | Controllo |
| ready | Nothing to fix: the test can be saved. | Niente da correggere: il test può essere salvato. |
| tryIt | Try it | Prova |
| discardQuestion | Discard your changes? | Annullare le modifiche? |
| discard | Discard changes | Annulla le modifiche |
| keepEditing | Go on editing | Continua a modificare |
| cannotSave | The test could not be saved. | Non è stato possibile salvare il test. |
| notReady | There is still something to fix | C'è ancora qualcosa da correggere |

## identifierFooter

### en

The identifier is written in every saved session. Lowercase letters, digits and hyphens.

### it

L'identificativo viene scritto in ogni sessione salvata. Lettere minuscole, cifre e trattini.

## identifierFixedFooter

### en

The identifier is written in every saved session, so it stays as it is. Change the version when you change a test you have already collected data with.

### it

L'identificativo viene scritto in ogni sessione salvata, quindi resta com'è. Cambia la versione quando modifichi un test con cui hai già raccolto dati.

## categoriesFooter

### en

Targets are what the test is about; attributes are what they are sorted with, such as good and bad.

### it

I target sono ciò che il test studia; gli attributi sono ciò con cui vengono classificati, per esempio positivo e negativo.

## wordsFooter

### en

One word per line, or separated by commas. A list can be pasted.

### it

Una parola per riga, oppure separate da virgole. Si può incollare un elenco.

## positiveScoreFooter

### en

The pairing that was easier when the score is above zero. Saved scores always point this way, whichever sides a session used.

### it

L'abbinamento più facile quando il punteggio è sopra lo zero. I punteggi salvati hanno sempre questo verso, qualunque lato abbia usato la sessione.

## sourcesFooter

### en

One per line: where the words and texts come from, and what to cite.

### it

Una per riga: da dove vengono parole e testi, e che cosa citare.

## tryItFooter

### en

A short run in which every block shows each category once. Nothing is saved.

### it

Una prova breve in cui ogni blocco mostra ogni categoria una volta. Non viene salvato nulla.

# The editor: pictures

| name | English | Italiano |
|---|---|---|
| pictures | Pictures | Immagini |
| picture | Picture | Immagine |
| addFromPhotos | Add pictures from your photos | Aggiungi immagini dalle tue foto |
| addFromFiles | Add pictures from files | Aggiungi immagini dai file |
| addingPictures | Adding the pictures… | Aggiunta delle immagini… |
| unreadablePictures | Pictures that could not be read: {count} | Immagini che non è stato possibile leggere: {count} |
| pictureDescription | What it shows | Che cosa mostra |
| noDescription | No description | Senza descrizione |
| pictureFacts | {width} × {height} pixels · {size} KB · {type} | {width} × {height} pixel · {size} KB · {type} |
| removePicture | Remove the picture | Rimuovi l'immagine |

## picturesFooter

### en

Pictures are shown like the words, and are the same in every language. Each one is made to fit: at most 720 pixels on its longer side, and without the place and the time a camera writes into a photo.

### it

Le immagini vengono mostrate come le parole, e sono le stesse in ogni lingua. Ognuna viene adattata: al massimo 720 pixel sul lato lungo, e senza il luogo e l'ora che una fotocamera scrive in una foto.

## noRoomForPictures

### en

There is no room for more pictures: those of a test may weigh 6 MB together. Pictures left out: {count}

### it

Non c'è spazio per altre immagini: quelle di un test possono pesare 6 MB in tutto. Immagini lasciate fuori: {count}

## pictureNameFooter

### en

The name is what the data files show for this picture: now “{name}”. Lowercase letters, digits and hyphens.

### it

Il nome è ciò che i file di dati mostrano per questa immagine: ora «{name}». Lettere minuscole, cifre e trattini.

## pictureNameRefused

### en

This name cannot be used: it is empty, or another picture or a word of the test has it. The picture is still called “{name}”.

### it

Questo nome non si può usare: è vuoto, oppure è già di un'altra immagine o di una parola del test. L'immagine si chiama ancora «{name}».

## pictureDescriptionFooter

### en

A screen reader says it in place of the picture. Optional.

### it

Uno screen reader lo legge al posto dell'immagine. Facoltativo.

# The editor: languages

| name | English | Italiano |
|---|---|---|
| defaultLanguage | default | predefinita |
| addLanguage | Add the language | Aggiungi la lingua |
| languageCode | Code of a new language, such as fr | Codice di una nuova lingua, per esempio fr |
| removeLanguage | Remove {name} | Rimuovi {name} |
| languageExists | The test already has {name}. | Il test ha già {name}. |

## languagesFooter

### en

A new language starts as a copy of the default one, for you to translate. Participants get the language of their device when the test has it, and the default one otherwise.

### it

Una nuova lingua parte come copia di quella predefinita, da tradurre. I partecipanti vedono la lingua del loro dispositivo quando il test la prevede, altrimenti quella predefinita.

# The editor: the texts of a test

| name | English | Italiano |
|---|---|---|
| textAbout | Description (optional) | Descrizione (facoltativa) |
| textTestType | Line above the name | Riga sopra il nome |
| textAskName | Request for the participant's name | Richiesta del nome del partecipante |
| textNameLabel | Label of the name on the result page | Etichetta del nome nella pagina del risultato |
| textUnknownName | Name shown when none was entered | Nome mostrato quando non è stato inserito |
| textStart | Start button | Pulsante di inizio |
| textContinue | Continue button | Pulsante per continuare |
| textLeft | Left button | Pulsante sinistro |
| textRight | Right button | Pulsante destro |
| textOr | Word between two labels | Parola tra due etichette |
| textBlock | Block {number} · {trials} trials | Blocco {number} · {trials} prove |
| textYourScore | Line above the score | Riga sopra il punteggio |
| textWhichSuggests | Words before the result text | Parole prima del testo del risultato |
| resultTexts | Result texts | Testi del risultato |
| writeFromNames | Write these from the category names | Scrivili a partire dai nomi delle categorie |
| textNotValid | Message when the test is not valid | Messaggio quando la prova non è valida |
| textMoreInfo | Further information (optional) | Ulteriori informazioni (facoltative) |

## instructionsFooter

### en

Shown before each block, under the labels of its categories.

### it

Mostrate prima di ogni blocco, sotto le etichette delle sue categorie.

## resultTextsFooter

### en

One for each range of the score, from the most positive to the most negative.

### it

Uno per ogni intervallo del punteggio, dal più positivo al più negativo.

# The editor: what is still to put right

| name | English | Italiano |
|---|---|---|
| issueNoName | The test has no name. | Il test non ha un nome. |
| issueIdTaken | Another test already has this identifier. | Un altro test ha già questo identificativo. |
| issueNoVersion | The version is empty. | La versione è vuota. |
| issueNoLabel | {category} has no label. | {category} non ha un'etichetta. |
| issueNoWords | {category} has no words. | {category} non ha parole. |
| issueRepeatedWord | {category} lists “{word}” twice. | {category} contiene «{word}» due volte. |
| issueSharedWord | “{word}” is in both {category} and {other}. | «{word}» è sia in {category} sia in {other}. |

## issueInvalidId

### en

The identifier must be 1 to 64 lowercase letters, digits or hyphens, and start with a letter or digit.

### it

L'identificativo deve avere da 1 a 64 lettere minuscole, cifre o trattini, e iniziare con una lettera o una cifra.

## issueNoButtonText

### en

The start or the continue button has no text.

### it

Il pulsante di inizio o quello per continuare non ha testo.

## issueInvalidLanguage

### en

“{code}” is not a language code: use two or three lowercase letters, such as en or it.

### it

«{code}» non è un codice di lingua: servono due o tre lettere minuscole, come en o it.

## issuePictureNamedAsWord

### en

The picture “{name}” has the name of one of the words. Give the picture another name.

### it

L'immagine «{name}» ha il nome di una delle parole. Dai un altro nome all'immagine.
