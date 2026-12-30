# Conciliador de NF-e & Pedidos — Java 21

> **No ar, testável agora (GitHub Pages):** https://morgadoxss.github.io/conciliador-nfe-java/ · **Portfólio:** https://morgadoxss.github.io/portfolio/ · **Autor:** Guilherme Broggio Sousa ([@Morgadoxss](https://github.com/Morgadoxss))

![Tela real do Conciliador de NF-e & Pedidos](docs/preview.jpg)

Motor em **Java 21** (zero dependências externas) para ler lotes de XMLs de NF-e, validar CNPJ e chave de acesso (módulo 11), conferir soma de itens/frete/impostos com `BigDecimal` e cruzar cada nota com o pedido de compra correspondente.

## Estudo de caso

- **Problema:** na rotina administrativa e de operações (Nadir / B4B Imports), conferir NF-e e nota de carga contra pedidos de compra manualmente deixa passar divergências de preço, quantidade faltante, imposto fora do padrão ou CNPJ inválido.
- **O que eu fiz:** desenvolvi em Java 21 (`records`, `BigDecimal`, DOM XML com proteção XXE desabilitando `DOCTYPE`) um conciliador multi-itens que valida CNPJ/chave de 44 dígitos, confere totais (`vProd + vIPI + vFrete - vDesc = vNF`), aplica tolerância de 2% no preço unitário, classifica status (`Conferida`/`Divergente`/`Pendente`) e exporta CSV, SQL (DDL + `INSERT`), JSON e painel HTML interativo (tema **GitHub Primer Dark · Ribbon / BI**).
- **Resultado:** lote de **72 XMLs multi-itens** (`200` itens, Jul–Dez 2026, `10` fornecedores, `65` pedidos) auditado automaticamente (`44` conferidas, `21` divergentes e `7` pendentes), **`32` testes automatizados** passando e painel no ar com 4 abas: Visão Geral, inspetor Notas × Pedidos item a item, Validador Mod-11/XML ao vivo e Motor Java & SQL.

## Regras auditadas

- Dígitos verificadores de **CNPJ** e **chave de acesso NF-e (44 dígitos)** via módulo 11
- Soma dos itens (`det/prod/vProd`) e soma de **IPI** (`det/imposto/IPI/vIPI`) vs. `ICMSTot`
- Fechamento financeiro: `vProd + vIPI + vFrete - vDesc == vNF`
- Cruzamento `xPed` × `data/pedidos.csv` por item (CNPJ do fornecedor, quantidade, tolerância de 2% no preço unitário e ICMS esperado)
- Segurança: parser XML configurado com `FEATURE_SECURE_PROCESSING` e `disallow-doctype-decl` (proteção contra XXE)

## Como compilar, testar e rodar

Requer apenas **JDK 21** (sem Maven/Gradle obrigatórios):

```bash
make build   # compila src/ com --release 21
make test    # executa os 32 testes em ConciliadorTest
make run     # concilia data/xml/ e gera output/ + docs/index.html
make serve   # sobe servidor HTTP nativo em http://localhost:8080 (/api/conciliacao)
```

## Saídas geradas

- `output/conciliacao.csv` — separador `;` + BOM UTF-8 (abre direto no Excel/Power BI)
- `output/conciliacao.sql` — `CREATE TABLE` + `INSERT`s prontos para PostgreSQL/SQLite
- `output/conciliacao.json` — payload usado pela API `/api/conciliacao`
- `docs/index.html` — relatório interativo publicado no GitHub Pages

> **Dados 100% fictícios.** CNPJs, fornecedores, pedidos e valores foram gerados exclusivamente para demonstração; nenhum dado interno de empresa real é utilizado.
