$ErrorActionPreference = 'Stop'
$api = 'http://localhost:8080/commandes-service/commandes'

function Test-Commande([int]$client, [int]$produit, [string]$attendu) {
    $cle = "tp8-$([guid]::NewGuid())"
    $corps = @{
        clientId = $client
        lignesCommande = @(@{ produitId = $produit; quantite = 2 })
    } | ConvertTo-Json -Depth 4

    $reponse = Invoke-WebRequest -UseBasicParsing -Method Post -Uri "$api/new" `
        -Headers @{idempotencyKey = $cle} -ContentType 'application/json' -Body $corps
    if ($reponse.StatusCode -ne 202) { throw "HTTP $($reponse.StatusCode)" }
    $url = [string]$reponse.Headers.Location
    Write-Host "202 $url - $cle"
    for ($i = 0; $i -lt 60; $i++) {
        $commande = Invoke-RestMethod $url
        if ($commande.statut -in 'CONFIRMEE', 'ANNULEE') { break }
        Start-Sleep -Seconds 1
    }
    if ($commande.statut -ne $attendu) { throw "Attendu $attendu, reçu $($commande.statut)" }
    if ($attendu -eq 'CONFIRMEE' -and ($commande.prixTotal -ne 25 -or $commande.emailClient -ne 'salma@example.org')) {
        throw 'Prix ou adresse incorrects'
    }
    $commande | Select-Object id, statut, emailClient, prixTotal
}

Test-Commande 1 6 'CONFIRMEE'
Test-Commande 1 1 'ANNULEE'
Test-Commande 3 6 'ANNULEE'
