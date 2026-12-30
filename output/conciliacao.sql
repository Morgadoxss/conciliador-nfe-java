CREATE TABLE IF NOT EXISTS nfe_conciliacao (
  chave_acesso VARCHAR(44) PRIMARY KEY,
  numero_nf VARCHAR(20) NOT NULL,
  data_emissao DATE NOT NULL,
  fornecedor VARCHAR(160) NOT NULL,
  cnpj_emitente VARCHAR(14) NOT NULL,
  numero_pedido VARCHAR(40),
  valor_nf NUMERIC(14,2) NOT NULL,
  diferenca_valor NUMERIC(14,2) NOT NULL,
  status VARCHAR(20) NOT NULL,
  cnpj_valido BOOLEAN NOT NULL,
  chave_valida BOOLEAN NOT NULL,
  divergencias TEXT
);

INSERT INTO nfe_conciliacao VALUES ('35261122333444000181550010000010011700010017', '1001', '2026-11-03', 'Mineração Paulista S.A.', '22333444000181', 'PC-2026-001', 15250.00, 0.00, 'Conferida', true, true, '');
INSERT INTO nfe_conciliacao VALUES ('35261133444555000181550010000010021700010022', '1002', '2026-11-05', 'Química Bandeirantes Ltda', '33444555000181', 'PC-2026-002', 54370.00, 0.00, 'Conferida', true, true, '');
INSERT INTO nfe_conciliacao VALUES ('35261111222333000181550010000010031700010038', '1003', '2026-11-08', 'Alfa Embalagens Ltda', '11222333000181', 'PC-2026-003', 10900.00, 1120.00, 'Divergente', true, true, 'Preço unitário acima da tolerância (2%)');
INSERT INTO nfe_conciliacao VALUES ('35261122333444000181550010000010041700010043', '1004', '2026-11-10', 'Mineração Paulista S.A.', '22333444000181', 'PC-2026-004', 5990.00, 0.00, 'Conferida', true, true, '');
INSERT INTO nfe_conciliacao VALUES ('35261166777888000181550010000010051700010059', '1005', '2026-11-14', 'Madeireira Alto Tietê Ltda', '66777888000181', 'PC-2026-005', 7584.00, -816.00, 'Divergente', true, true, 'Quantidade divergente');
INSERT INTO nfe_conciliacao VALUES ('35261155666777000181550010000010061700010064', '1006', '2026-11-17', 'Delta EPI e Segurança Ltda', '55666777000181', 'PC-2026-006', 2125.00, 0.00, 'Conferida', true, true, '');
INSERT INTO nfe_conciliacao VALUES ('35261111222333000181550010000010071700010070', '1007', '2026-11-19', 'Alfa Embalagens Ltda', '11222333000181', 'PC-2026-007', 9815.00, 481.25, 'Divergente', true, true, 'ICMS destacado divergente');
INSERT INTO nfe_conciliacao VALUES ('35261144555666000181550010000010081700010085', '1008', '2026-11-22', 'Vetor Transportes e Logística', '44555666000181', NULL, 3850.00, 0.00, 'Pendente', true, true, 'Pedido não localizado');
INSERT INTO nfe_conciliacao VALUES ('35261133444555000181550010000010091700010090', '1009', '2026-11-25', 'Química Bandeirantes Ltda', '33444555000181', 'PC-2026-009', 10036.00, 576.00, 'Divergente', true, true, 'Preço unitário acima da tolerância (2%)');
INSERT INTO nfe_conciliacao VALUES ('35261155666777000181550010000010101700010105', '1010', '2026-11-29', 'Delta EPI e Segurança Ltda', '55666777000181', 'PC-2026-010', 2457.00, 0.00, 'Conferida', true, true, '');
INSERT INTO nfe_conciliacao VALUES ('35261266777888000181550010000010111700010114', '1011', '2026-12-02', 'Madeireira Alto Tietê Ltda', '66777888000181', 'PC-2026-011', 5130.00, 150.00, 'Divergente', true, true, 'Total da NF diverge de vProd + frete - desc');
INSERT INTO nfe_conciliacao VALUES ('35261244555666000181550010000010121700010120', '1012', '2026-12-05', 'Vetor Transportes e Logística', '44555666000180', 'PC-2026-012', 3815.00, 0.00, 'Divergente', false, true, 'CNPJ emitente inválido | CNPJ diferente do pedido');
