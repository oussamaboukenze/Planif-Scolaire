# TP 8 · Suivre une commande de sa création à sa compensation

Le laboratoire s'exécute dans le dépôt Planif-Scolaire. Il possède quatre applications autonomes, un contrat Java pur et une bibliothèque Spring de transport. Chaque application embarque sa propre copie de la bibliothèque et écrit dans sa propre base H2. La notification scolaire reste indépendante. Aucune classe de demande d'e-mail e-commerce n'existait à retirer dans ce dépôt.

## Préparer la séance

Utiliser Java 17 ou 21, Maven Wrapper, PowerShell et Docker Desktop en mode Linux. Libérer les ports 8080, 8181 à 8183, 9092, 8090, 8025 et 1025. Le Compose du TP est distinct du Compose scolaire. Le service commandes accepte directement le chemin préfixé du sujet sur 8080, sans démarrer Eureka ni la passerelle scolaire.

Depuis la racine du dépôt, exécuter chaque commande et vérifier son succès avant la suivante.

```powershell
.\mvnw.cmd -pl com.ecom:commandes-service,com.ecom:clients-service,com.ecom:catalogue-service,com.ecom:notification-service -am package
docker compose -f tp8/compose.yaml up -d kafka kafka-ui mailpit
docker compose -f tp8/compose.yaml run --rm topics
.\tp8\demarrer.ps1
```

Le script affiche les PID. Attendre « Started Application » dans les quatre fichiers `tp8/*-service/target/service.log`. Pour une séance en terminal, on peut aussi lancer chaque JAR depuis tp8 avec `java -jar commandes-service/target/commandes-service-1.0.jar` et les trois noms correspondants. Garder ce répertoire de travail pour retrouver les bases au redémarrage.

```powershell
.\tp8\verifier.ps1
```

Sur une base neuve, attendre les trois résultats suivants. Le test nominal consomme deux cahiers à chaque exécution. L'amorçage préserve le stock restant.

| Client | Produit × quantité | État final | Effet |
|---|---|---|---|
| 1 | 6 × 2 | CONFIRMEE | 25 MAD, une réservation ACQUISE, un message dans [Mailpit](http://localhost:8025) |
| 1 | 1 × 2 | ANNULEE | produit refusé, aucun débit |
| 3 | 6 × 2 | ANNULEE | client inactif, aucun fait produit.* |

Pour arrêter les JVM, utiliser `Stop-Process -Id` avec les seuls PID affichés par le script, puis `docker compose -f tp8/compose.yaml down`. Les données persistent. Pour reprendre, relancer Compose et les applications.

## Lecture guidée

1. Dans `contrat-event`, suivre les méthodes depuis. L'identifiant d'occurrence change à chaque fait. Le correlationId reste la clé HTTP et le causationId reprend l'eventId précédent. La clé Kafka est l'identifiant de commande. Trois partitions par topic ne garantissent aucun ordre entre topics.
2. Dans `commandes-service`, lire ApiCommandes, Commandes puis CommandeMapper. Le POST renvoie 202 et Location. Seul GET /commandes/{id}/detail appelle les deux clients Feign. Une clé HTTP déjà enregistrée restitue la première commande. Utiliser une nouvelle clé pour un autre panier.
3. Dans `clients-service`, le client actif fournit l'adresse figée. Dans `catalogue-service`, les produits sont verrouillés par identifiant croissant. Tous les stocks sont vérifiés avant débit. Le catalogue garde les quantités réellement débitées pour compenser.
4. Dans Commandes, lire la clause WHERE de transition. Un résultat produit peut faire passer directement EN_ATTENTE_CLIENT à CONFIRMEE ou ANNULEE. Une validation tardive modifie zéro ligne. Une annulation reçue ne produit jamais d'autre annulation.
5. Dans `transport`, suivre Publication → Relais → Outbox.acquitter. La livraison est at-least-once. Chaque consommateur rend son traitement idempotent par une marque persistée dans la même transaction que l'effet. Un SMTP qui accepte le courrier juste avant un échec du commit peut toutefois provoquer un doublon. Le réglage acks=1 vise le broker unique du TP.
6. Comparer le commit V8.0.5 et la version finale. En V8.0, un arrêt Kafka après commit peut perdre le message. En V8.1, le JSON persiste avant commit, puis le relais réutilise exactement cette chaîne. Les réglages de config-repo/tp8.properties sont embarqués au build. Reconstruire après modification.

## Manipulations et preuves

Ouvrir [Kafka UI](http://localhost:8090) et les consoles H2 sur chaque port HTTP au chemin /h2-console. Utiliser `jdbc:h2:file:./data/tp8/commandes-service` et remplacer le dernier segment selon le service, utilisateur sa, mot de passe vide. Exécuter chaque requête chez le propriétaire concerné.

```sql
-- Commandes
select id, idempotency_key, statut, email_client, prix_total from commande;
-- Catalogue
select id, stock from produit;
select commande_id, statut from reservation;
-- Producteurs
select event_id, cle_partition, topic, statut, cree_le, envoye_le, payload from outbox_event order by id;
-- Les quatre services, remplacer l'UUID par celui du fait reçu
select count(*) from processed_event where event_id = '00000000-0000-0000-0000-000000000000';
```

Pour créer une seule commande, reprendre ce bloc à chaque exercice.

```powershell
$cle = [guid]::NewGuid().ToString()
$body = '{"clientId":1,"lignesCommande":[{"produitId":6,"quantite":2}]}'
$r = Invoke-WebRequest -UseBasicParsing -Method Post -Uri http://localhost:8080/commandes/new -Headers @{idempotencyKey=$cle} -ContentType application/json -Body $body
$r.StatusCode
Invoke-RestMethod ([string]$r.Headers.Location)
```

- **T1 et T-inbox.** Dans Kafka UI, recopier clé et valeur brutes du même commande.client.validee, puis du même commande.confirmee sur leurs topics respectifs. Vérifier une réservation, un e-mail, une marque par eventId et le log « déjà traité ». Redémarrer et rejouer. Modifier ensuite uniquement l'eventId de produit.reservee. La transition SQL bloque une seconde confirmation. Un UUID inédit sur commande.confirmee constitue pour SMTP un nouveau fait. L'inbox seule ne couvre pas ce cas.
- **Compensation.** Copier le JSON de commande.confirmee sur commande.annulee avec la même clé Kafka, un nouvel UUID, causationId égal à l'ancien eventId, occurredAt actualisé en UTC et motif « exercice ». Conserver correlationId et commande. Vérifier ANNULEE, LIBEREE et le stock initial. Refaire avec un autre UUID. Le stock ne doit plus bouger.
- **T3.** Arrêter seulement la JVM de notification, commander, vérifier CONFIRMEE, relancer cette JVM depuis tp8. Le groupe rattrape le message.
- **T4 et reprise.** Depuis la racine, lancer `docker compose -f tp8/compose.yaml stop kafka`, commander, vérifier 202 et statut technique 0. Attendre le log d'échec avant `docker compose -f tp8/compose.yaml start kafka`. Le relais balaie toutes les 15 secondes les lignes de plus de 20 secondes. Observer envoye_le, statut 1 et CONFIRMEE. Rejouer ensuite comme dans T-inbox.
- **Rollback.** Le test rollbackAnnuleLesDeuxEcritures force une exception avant commit et vérifie les deux tables. Les tests Maven utilisent H2 en mémoire et des doublures Kafka/SMTP. Ils complètent les exercices réseau.

## Transposition à Planif-Scolaire

| Cas de référence | Proposition scolaire |
|---|---|
| commande.cree | service-planning enregistre un cours en attente |
| clients | service-utilisateurs valide le compte de l'enseignant |
| catalogue | service-referentiel réserve la salle et le créneau |
| produit.reservee ou produit.refusee | salle.reservee ou salle.refusee |
| commande.annulee | annulation du cours et libération unique du créneau |
| confirmation | notification-service avertit la classe |

Cette correspondance est un exercice de conception. Dans le code scolaire existant, auditer en priorité les publications de cours et d'absences de service-planning et service-presences, puis les e-mails irréversibles. Conserver eventId au rejeu et acquitter chez le producteur dans une transaction indépendante. Proposition de rétention pour le TP : chaque propriétaire purge ses lignes acquittées et ses marques après 30 jours seulement si la fenêtre de rejeu est plus courte. Ne jamais purger les lignes en attente.
