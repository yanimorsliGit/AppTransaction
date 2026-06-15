# Monnaie Transactions — Application Android locale

Application Android simple pour gérer des transactions de monnaie par personne, avec sauvegarde et restauration via Google Drive.

## Fonctionnalités

- Écran d'accueil avec affichage par personne.
- Ajout, suppression et modification du nom d'une personne.
- Clic sur une personne → affichage de ses transactions.
- Chaque transaction est affichée comme une fiche avec des lignes de champs, pas comme un tableau.
- Champs d'une transaction :
  - montant en euros ;
  - équivalent en dinars algériens, optionnel ;
  - taux de change, optionnel ;
  - type : `À rendre` ou `À moi` ;
  - date d'ajout.
- Ajout et modification d'une transaction.
- L'équivalent en dinars est recalculé automatiquement avec la formule : euros × taux quand un taux est renseigné.
- Affichage des montants et taux avec maximum 2 chiffres après la virgule.
- Onglet **Statistiques** : total des transactions `À rendre`, total des transactions `À moi`, et solde net.
- Onglet **Sauvegarde** à côté de `Personnes` et `Statistiques`, regroupant l’export et la restauration.
- Base de données locale SQLite : les données restent sauvegardées sur le téléphone.
- Interface moderne sans dépendance externe.

## Sauvegarde Google Drive

L’application contient un troisième onglet **Sauvegarde**, à côté de **Personnes** et **Statistiques**. Cet onglet regroupe les deux actions suivantes.

### Sauvegarder

1. Appuie sur **Sauvegarder**.
2. Android ouvre son sélecteur de fichiers.
3. Choisis **Google Drive** comme emplacement.
4. Choisis le dossier et confirme le nom du fichier JSON.

Le fichier contient :

- toutes les personnes ;
- toutes les transactions ;
- les montants en euros et en dinars ;
- les taux de change ;
- les types `À rendre` / `À moi` ;
- les dates d'ajout.

### Restaurer

1. Appuie sur **Restaurer**.
2. Sélectionne un fichier JSON créé par l'application.
3. L'application vérifie le format du fichier.
4. Une confirmation affiche le nombre de personnes et de transactions à restaurer.
5. Après confirmation, les données actuelles sont remplacées par celles de la sauvegarde.

La restauration s'effectue dans une transaction SQLite : si une erreur survient, les données existantes sont conservées.

> Le fichier JSON n'est pas chiffré. Conserve-le dans un emplacement privé de ton Google Drive.

## Sauvegarde automatique Android

La sauvegarde automatique Android est activée dans le manifeste avec des règles explicites pour la base SQLite. Android peut utiliser cette sauvegarde lors d'une réinstallation ou d'un changement de téléphone. Cette sauvegarde système est gérée par Android et n'apparaît pas comme un fichier JSON manuel dans ton Drive.

## Structure du projet

```txt
MonnaieTransactionsAndroid/
├── app/
│   ├── build.gradle
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/ilyes/monnaie/MainActivity.java
│       └── res/
│           └── xml/
│               ├── backup_rules.xml
│               └── data_extraction_rules.xml
├── build.gradle
├── gradle.properties
├── settings.gradle
└── .github/workflows/build-apk.yml
```

## Générer l'APK avec Android Studio

1. Ouvre Android Studio.
2. Clique sur **Open**.
3. Sélectionne le dossier `MonnaieTransactionsAndroid`.
4. Attends la synchronisation Gradle.
5. Va dans **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
6. L'APK sera généré ici :

```txt
app/build/outputs/apk/debug/app-debug.apk
```

Tu peux ensuite copier ce fichier sur ton téléphone Android et l'installer.

## Remarque

Cette application ne fait pas de vrais virements et ne se connecte à aucune banque. C'est un registre local de suivi de transactions.
