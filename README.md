# Conciliador de NF-e & Pedidos — Java 21

> **No ar, testável agora (GitHub Pages):** https://morgadoxss.github.io/conciliador-nfe-java/ · **Portfólio:** https://morgadoxss.github.io/portfolio/ · **Autor:** Guilherme Broggio Sousa ([@Morgadoxss](https://github.com/Morgadoxss))

![Tela real do Conciliador de NF-e & Pedidos](docs/preview.jpg)

Motor em **Java 21** (zero dependências externas) para ler lotes de XMLs de NF-e, validar CNPJ e chave de acesso (módulo 11), conferir soma de itens/frete/impostos com `BigDecimal` e cruzar cada nota com o pedido de compra correspondente.

## Estudo de caso

- **Problema:** na rotina administrativa e de operações (Nadir / B4B Imports), conferir NF-e e nota de carga contra pedidos de compra manualmente deixa passar divergências de preço, quantidade faltante, imposto fora do padrão ou CNPJ inválido.
- **O que eu fiz:** desenvolvi em Java 21 (`records`, `BigDecimal`, DOM XML com proteção XXE desabilitando `DOCTYPE`) um conciliador que valida CNPJ/chave de 44 dígitos, confere totais (`vProd + vFrete - vDesc = vNF`), aplica tolerância de 2% no preço unitário, classifica status (`Conferida`/`Divergente`/`Pendente`) e exporta CSV, SQL (DDL + `INSERT`), JSON e relatório HTML interativo.
- **Resultado:** lote de 12 XMLs fictícios auditado automaticamente (`5` conferidas, `6` divergentes e `1` pendente), `18` testes automatizados passando no CI e relatório interativo publicado no GitHub Pages com filtros, gráficos e detalhe do XML por nota.

## Regras auditadas

- Dígitos verificadores de **CNPJ** e **chave de acesso NF-e (44 dígitos)** via módulo 11
- Soma dos itens (`det/prod/vProd`) vs. total de produtos (`ICMSTot/vProd`)
- Fechamento financeiro: `vProd + vFrete - vDesc == vNF`
- Cruzamento `xPed` × `data/pedidos.csv` (CNPJ do fornecedor, quantidade, tolerância de 2% no preço unitário e ICMS esperado)
- Segurança: parser XML configurado com `FEATURE_SECURE_PROCESSING` e `disallow-doctype-decl` (proteção contra XXE)

## Como compilar, testar e rodar

Requer apenas **JDK 21** (sem Maven/Gradle obrigatórios):

```bash
make build   # compila src/ com --release 21
make test    # executa os 18 testes em ConciliadorTest
make run     # concilia data/xml/ e gera output/ + docs/index.html
make serve   # sobe servidor HTTP nativo em http://localhost:8080 (/api/conciliacao)
```

## Saídas geradas

- `output/conciliacao.csv` — separador `;` + BOM UTF-8 (abre direto no Excel/Power BI)
- `output/conciliacao.sql` — `CREATE TABLE` + `INSERT`s prontos para PostgreSQL/SQLite
- `output/conciliacao.json` — payload usado pela API `/api/conciliacao`
- `docs/index.html` — relatório interativo publicado no GitHub Pages

> **Dados 100% fictícios.** CNPJs, fornecedores, pedidos e valores foram gerados exclusivamente para demonstração; nenhum dado interno de empresa real é utilizado.
