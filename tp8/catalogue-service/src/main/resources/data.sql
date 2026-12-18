MERGE INTO produit p USING (VALUES (1, 'Livre', 80.00, 0), (6, 'Cahier', 12.50, 100))
    s(id, nom, prix, stock) ON p.id = s.id
WHEN NOT MATCHED THEN INSERT (id, nom, prix, stock) VALUES (s.id, s.nom, s.prix, s.stock);
