# Vérifications de la version 8.1

Le 15 décembre 2026, le réacteur Maven limité aux six modules du TP a produit les quatre JAR avec le JDK 21. Les sept tests Spring/H2 ont réussi, sans échec ni test ignoré. La suite du projet scolaire et l'exécution réseau de la version intermédiaire 8.0 ne font pas partie de ce relevé.

| Service | Tests Maven |
|---|---|
| Commandes | Rollback, arrivée du stock avant le client, reprise du JSON après panne |
| Clients | Décision unique et refus du client inactif |
| Catalogue | Débit et compensation uniques, refus sans débit |
| Notification | Échec SMTP, nouvel essai puis rejeu ignoré |

## Exécution locale avec Kafka et Mailpit

La commande de création a listé les sept topics. Les services ont utilisé leurs bases H2 fichier. Les opérations de rejeu ont été réalisées avec les outils CLI du broker. Kafka UI est proposé dans le guide pour les manipulations en séance.

| Commande | Manipulation | Observation |
|---|---|---|
| 1 | Client 1, deux unités du produit 6 | 202 puis CONFIRMEE, 25 MAD. GET detail a renvoyé Salma et Cahier. Un e-mail a été reçu. |
| 2 | Produit 1 épuisé | 202 puis ANNULEE, aucune réservation |
| 3 | Client 3 inactif | 202 puis ANNULEE, aucun prix et aucune réservation |
| 1 | Rejeu de commande.confirmee | Log « déjà traité », un seul courrier et une seule marque pour 2c7c6e4f-e555-4c4e-9221-6c1ba3f85662 |
| 4 | Arrêt de Kafka avant le POST | 202, EN_ATTENTE_CLIENT, échec journalisé, puis CONFIRMEE après reprise. Création à 10 h 22 min 54 s UTC, acquittement à 10 h 23 min 21 s UTC. |
| 5 | Notification arrêtée | CONFIRMEE avec deux courriers déjà présents. Le troisième est arrivé après redémarrage de la notification. |
| 1 | Deux publications de la même annulation | ANNULEE, réservation LIBEREE. Les commandes 4 et 5 conservent leurs réservations ACQUISE. Stock du produit 6 égal à 96 sur 100. |

## Contrôle SQL après arrêt des JVM

| Base | Marques processed_event | Outbox acquittée | En attente |
|---|---:|---:|---:|
| commandes | 12 | 10 | 0 |
| clients | 5 | 5 | 0 |
| catalogue | 7 | 4 | 0 |
| notification | 3 | sans publication | 0 |

Les identifiants et le stock correspondent à cette séance. Une relance conserve les données et attribue de nouveaux identifiants. Le statut 0 pendant la panne a été vérifié par le test de reprise sur H2 en mémoire via le filtre du relais. La lecture SQL des bases fichier a eu lieu après la reprise.
