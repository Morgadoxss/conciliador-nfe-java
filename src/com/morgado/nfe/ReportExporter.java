package com.morgado.nfe;

import com.morgado.nfe.Models.ItemConciliacao;
import com.morgado.nfe.Models.ItemNfe;
import com.morgado.nfe.Models.NotaFiscal;
import com.morgado.nfe.Models.PedidoCompra;
import com.morgado.nfe.Models.ResultadoConciliacao;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class ReportExporter {
    private ReportExporter() {}

    public static void exportAll(List<ResultadoConciliacao> results, Path outputDir, Path docsDir) throws IOException {
        Files.createDirectories(outputDir);
        Files.createDirectories(docsDir);
        Files.writeString(outputDir.resolve("conciliacao.csv"), buildCsv(results), StandardCharsets.UTF_8);
        Files.writeString(outputDir.resolve("conciliacao.sql"), buildSql(results), StandardCharsets.UTF_8);
        Files.writeString(outputDir.resolve("conciliacao.json"), buildJson(results), StandardCharsets.UTF_8);
        Files.writeString(docsDir.resolve("index.html"), buildHtml(results), StandardCharsets.UTF_8);
    }

    public static String buildCsv(List<ResultadoConciliacao> results) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append("NF;Serie;Emissao;Fornecedor;CNPJ;Pedido;Itens;vProd (R$);ICMS (R$);IPI (R$);Frete (R$);Valor NF (R$);Diferenca (R$);Status;CNPJ Valido;Chave Valida;Divergencias\r\n");
        for (ResultadoConciliacao r : results) {
            NotaFiscal n = r.nota();
            sb.append(csv(n.numero())).append(';')
              .append(csv(n.serie())).append(';')
              .append(csv(n.dataEmissao())).append(';')
              .append(csv(n.fornecedor())).append(';')
              .append(csv(CnpjValidator.formatCnpj(n.cnpjEmitente()))).append(';')
              .append(csv(r.numeroPedido())).append(';')
              .append(n.itens().size()).append(';')
              .append(csv(brlNum(n.vProd()))).append(';')
              .append(csv(brlNum(n.vIcms()))).append(';')
              .append(csv(brlNum(n.vIpi()))).append(';')
              .append(csv(brlNum(n.vFrete()))).append(';')
              .append(csv(brlNum(n.vNf()))).append(';')
              .append(csv(brlNum(r.diferencaValor()))).append(';')
              .append(csv(r.status())).append(';')
              .append(r.cnpjValido() ? "Sim" : "Nao").append(';')
              .append(r.chaveValida() ? "Sim" : "Nao").append(';')
              .append(csv(String.join(" | ", r.divergencias())))
              .append("\r\n");
        }
        return sb.toString();
    }

    public static String buildSql(List<ResultadoConciliacao> results) {
        StringBuilder sb = new StringBuilder();
        sb.append("CREATE TABLE IF NOT EXISTS nfe_conciliacao (\n");
        sb.append("  chave_acesso VARCHAR(44) PRIMARY KEY,\n");
        sb.append("  numero_nf VARCHAR(20) NOT NULL,\n");
        sb.append("  data_emissao DATE NOT NULL,\n");
        sb.append("  fornecedor VARCHAR(160) NOT NULL,\n");
        sb.append("  cnpj_emitente VARCHAR(14) NOT NULL,\n");
        sb.append("  numero_pedido VARCHAR(40),\n");
        sb.append("  qtd_itens INT NOT NULL,\n");
        sb.append("  valor_nf NUMERIC(14,2) NOT NULL,\n");
        sb.append("  icms_total NUMERIC(14,2) NOT NULL,\n");
        sb.append("  ipi_total NUMERIC(14,2) NOT NULL,\n");
        sb.append("  frete_total NUMERIC(14,2) NOT NULL,\n");
        sb.append("  diferenca_valor NUMERIC(14,2) NOT NULL,\n");
        sb.append("  status VARCHAR(20) NOT NULL,\n");
        sb.append("  cnpj_valido BOOLEAN NOT NULL,\n");
        sb.append("  chave_valida BOOLEAN NOT NULL,\n");
        sb.append("  divergencias TEXT\n");
        sb.append(");\n\n");
        for (ResultadoConciliacao r : results) {
            NotaFiscal n = r.nota();
            String po = r.numeroPedido().isBlank() ? "NULL" : sqlStr(r.numeroPedido());
            sb.append("INSERT INTO nfe_conciliacao VALUES (")
              .append(sqlStr(n.chaveAcesso())).append(", ")
              .append(sqlStr(n.numero())).append(", ")
              .append(sqlStr(n.dataEmissao())).append(", ")
              .append(sqlStr(n.fornecedor())).append(", ")
              .append(sqlStr(CnpjValidator.digitsOnly(n.cnpjEmitente()))).append(", ")
              .append(po).append(", ")
              .append(n.itens().size()).append(", ")
              .append(n.vNf().toPlainString()).append(", ")
              .append(n.vIcms().toPlainString()).append(", ")
              .append(n.vIpi().toPlainString()).append(", ")
              .append(n.vFrete().toPlainString()).append(", ")
              .append(r.diferencaValor().toPlainString()).append(", ")
              .append(sqlStr(r.status())).append(", ")
              .append(r.cnpjValido()).append(", ")
              .append(r.chaveValida()).append(", ")
              .append(sqlStr(String.join(" | ", r.divergencias())))
              .append(");\n");
        }
        return sb.toString();
    }

    public static String buildJson(List<ResultadoConciliacao> results) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < results.size(); i++) {
            ResultadoConciliacao r = results.get(i);
            NotaFiscal n = r.nota();
            String mes = n.dataEmissao().length() >= 7 ? n.dataEmissao().substring(0, 7) : "";
            String cfop = n.itens().isEmpty() ? "" : n.itens().get(0).cfop();
            if (i > 0) sb.append(',');
            sb.append('{')
              .append("\"arquivo\":").append(jsStr(n.arquivo())).append(',')
              .append("\"numero\":").append(jsStr(n.numero())).append(',')
              .append("\"serie\":").append(jsStr(n.serie())).append(',')
              .append("\"emissao\":").append(jsStr(n.dataEmissao())).append(',')
              .append("\"mes\":").append(jsStr(mes)).append(',')
              .append("\"chave\":").append(jsStr(n.chaveAcesso())).append(',')
              .append("\"fornecedor\":").append(jsStr(n.fornecedor())).append(',')
              .append("\"cnpj\":").append(jsStr(CnpjValidator.formatCnpj(n.cnpjEmitente()))).append(',')
              .append("\"cnpjRaw\":").append(jsStr(CnpjValidator.digitsOnly(n.cnpjEmitente()))).append(',')
              .append("\"pedido\":").append(jsStr(r.numeroPedido())).append(',')
              .append("\"cfop\":").append(jsStr(cfop)).append(',')
              .append("\"vProd\":").append(n.vProd().toPlainString()).append(',')
              .append("\"vIpi\":").append(n.vIpi().toPlainString()).append(',')
              .append("\"vFrete\":").append(n.vFrete().toPlainString()).append(',')
              .append("\"vDesc\":").append(n.vDesc().toPlainString()).append(',')
              .append("\"vIcms\":").append(n.vIcms().toPlainString()).append(',')
              .append("\"vNf\":").append(n.vNf().toPlainString()).append(',')
              .append("\"diff\":").append(r.diferencaValor().toPlainString()).append(',')
              .append("\"status\":").append(jsStr(r.status())).append(',')
              .append("\"cnpjValido\":").append(r.cnpjValido()).append(',')
              .append("\"chaveValida\":").append(r.chaveValida()).append(',')
              .append("\"divergencias\":[");
            for (int d = 0; d < r.divergencias().size(); d++) {
                if (d > 0) sb.append(',');
                sb.append(jsStr(r.divergencias().get(d)));
            }
            sb.append("],\"itens\":[");
            List<ItemConciliacao> itens = r.itensConciliados();
            for (int k = 0; k < itens.size(); k++) {
                ItemConciliacao ic = itens.get(k);
                ItemNfe it = ic.item();
                PedidoCompra po = ic.pedidoItem();
                if (k > 0) sb.append(',');
                sb.append('{')
                  .append("\"codigo\":").append(jsStr(it.codigo())).append(',')
                  .append("\"descricao\":").append(jsStr(it.descricao())).append(',')
                  .append("\"ncm\":").append(jsStr(it.ncm())).append(',')
                  .append("\"cfop\":").append(jsStr(it.cfop())).append(',')
                  .append("\"qtd\":").append(it.quantidade().toPlainString()).append(',')
                  .append("\"unit\":").append(it.valorUnitario().toPlainString()).append(',')
                  .append("\"total\":").append(it.valorTotal().toPlainString()).append(',')
                  .append("\"pIcms\":").append(it.aliquotaIcms().toPlainString()).append(',')
                  .append("\"vIcms\":").append(it.valorIcms().toPlainString()).append(',')
                  .append("\"pIpi\":").append(it.aliquotaIpi().toPlainString()).append(',')
                  .append("\"vIpi\":").append(it.valorIpi().toPlainString()).append(',')
                  .append("\"poQtd\":").append(po == null ? "null" : po.quantidade().toPlainString()).append(',')
                  .append("\"poUnit\":").append(po == null ? "null" : po.valorUnitario().toPlainString()).append(',')
                  .append("\"poIcms\":").append(po == null ? "null" : po.aliquotaIcms().multiply(BigDecimal.valueOf(100)).toPlainString()).append(',')
                  .append("\"qtdDiv\":").append(ic.qtdDivergente()).append(',')
                  .append("\"precoDiv\":").append(ic.precoDivergente()).append(',')
                  .append("\"icmsDiv\":").append(ic.icmsDivergente()).append(',')
                  .append("\"itemMissing\":").append(ic.itemNaoEncontrado())
                  .append('}');
            }
            sb.append("]}");
        }
        sb.append(']');
        return sb.toString();
    }

    private static String buildHtml(List<ResultadoConciliacao> results) {
        String dataJson = buildJson(results).replace("</", "<\\/");
        int totalNfs = results.size();
        String template = """
<!doctype html>
<html lang="pt-BR">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>Conciliador de NF-e &amp; Pedidos — Java 21</title>
  <style>
    :root{
      --bg:#0D1117;
      --nav:#010409;
      --nav-ink:#E6EDF3;
      --card:#161B22;
      --soft:#1F2630;
      --line:#30363D;
      --ink:#E6EDF3;
      --muted:#8B949E;
      --primary:#58A6FF;
      --primary-ink:#0D1117;
      --ok:#3FB950;
      --ok-bg:#0F2E1A;
      --warn:#D29922;
      --warn-bg:#342407;
      --bad:#F85149;
      --bad-bg:#3C1314;
      --radius:6px;
    }
    *{box-sizing:border-box}
    html,body{margin:0;padding:0;background:var(--bg);color:var(--ink);font-family:system-ui,-apple-system,"Segoe UI",Roboto,Arial,sans-serif;line-height:1.45;-webkit-font-smoothing:antialiased}
    a{color:var(--primary);text-decoration:none}
    a:hover{text-decoration:underline}
    .mono{font-family:ui-monospace,SFMono-Regular,Menlo,Monaco,Consolas,monospace}
    .tabular{font-variant-numeric:tabular-nums}
    .hidden{display:none!important}

    /* Top Ribbon Header (GitHub Primer Dark · Ribbon / BI) */
    .ribbon{background:var(--nav);color:var(--nav-ink);border-bottom:2px solid var(--primary);position:sticky;top:0;z-index:20}
    .ribbon-inner{max-width:1320px;margin:0 auto;padding:12px 18px;display:flex;flex-wrap:wrap;justify-content:space-between;align-items:center;gap:10px}
    .brand{display:flex;align-items:center;gap:10px;min-width:0;flex-wrap:wrap}
    .brand-dot{width:10px;height:10px;border-radius:3px;background:var(--primary);flex:none}
    .brand h1{margin:0;font-size:17px;font-weight:800;letter-spacing:-0.01em;white-space:nowrap}
    .brand-meta{font-size:12px;color:var(--muted);white-space:nowrap}
    .brand-links{display:flex;align-items:center;gap:12px;font-size:12.5px;font-weight:600}
    .brand-links a{color:var(--muted);white-space:nowrap}
    .brand-links a:hover{color:var(--ink)}
    .tabs{display:flex;flex-wrap:wrap;gap:6px}
    .tab{
      padding:6px 12px;border-radius:var(--radius);border:1px solid var(--line);
      background:transparent;color:var(--nav-ink);font:inherit;font-size:12.5px;font-weight:700;
      cursor:pointer;white-space:nowrap;transition:background .15s,border-color .15s,color .15s
    }
    .tab:hover{border-color:var(--primary);background:var(--soft)}
    .tab[aria-selected="true"]{background:var(--primary);border-color:var(--primary);color:var(--primary-ink)}
    .tab:focus-visible,.btn:focus-visible,select:focus-visible,input:focus-visible,textarea:focus-visible{
      outline:2px solid var(--primary);outline-offset:2px
    }

    /* Main Shell */
    .shell{max-width:1320px;margin:0 auto;padding:16px 18px 40px}

    /* Filter Ribbon */
    .filter-bar{
      display:flex;flex-wrap:wrap;align-items:center;gap:8px;
      background:var(--card);border:1px solid var(--line);border-radius:var(--radius);
      padding:10px 12px;margin-bottom:14px
    }
    .filter-bar input,.filter-bar select,.input-dark,.textarea-dark{
      background:var(--bg);color:var(--ink);border:1px solid var(--line);border-radius:var(--radius);
      padding:6px 10px;font:inherit;font-size:12.5px;min-height:34px
    }
    .filter-bar input{flex:1;min-width:190px}
    .filter-bar select{min-width:130px;max-width:220px}
    .spacer{flex:1}
    .btn{
      min-height:34px;padding:0 12px;border-radius:var(--radius);border:1px solid var(--line);
      background:var(--soft);color:var(--ink);font:inherit;font-size:12.5px;font-weight:700;
      cursor:pointer;white-space:nowrap;display:inline-flex;align-items:center;gap:6px
    }
    .btn:hover{border-color:var(--muted)}
    .btn.primary{background:var(--primary);border-color:var(--primary);color:var(--primary-ink)}
    .btn.primary:hover{filter:brightness(1.08)}
    .count-pill{font-size:12px;font-weight:700;color:var(--muted);padding:0 4px;white-space:nowrap}

    /* KPI Grid: 6 columns desktop -> 3 tablet -> 2 mobile (zero orphans!) */
    .kpis{display:grid;grid-template-columns:repeat(6,minmax(0,1fr));gap:10px;margin-bottom:14px}
    .kpi{
      background:var(--card);border:1px solid var(--line);border-left:3px solid var(--primary);
      border-radius:var(--radius);padding:11px 13px;min-width:0
    }
    .kpi.ok{border-left-color:var(--ok)}
    .kpi.bad{border-left-color:var(--bad)}
    .kpi.warn{border-left-color:var(--warn)}
    .kpi-lbl{font-size:11.5px;color:var(--muted);font-weight:600;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
    .kpi-val{font-size:21px;font-weight:800;color:var(--ink);margin:3px 0 2px;white-space:nowrap;letter-spacing:-0.02em}
    .kpi-sub{font-size:11.5px;color:var(--muted);white-space:nowrap;overflow:hidden;text-overflow:ellipsis}

    /* Cards & Grids */
    .card{background:var(--card);border:1px solid var(--line);border-radius:var(--radius);padding:14px;min-width:0}
    .card-title{font-size:13.5px;font-weight:800;color:var(--ink);margin:0 0 11px;display:flex;justify-content:space-between;align-items:center;gap:8px}
    .card-hint{font-size:11.5px;color:var(--muted);font-weight:500}
    .row-3{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:12px;margin-bottom:12px}
    .row-2{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px;margin-bottom:12px}

    /* Monthly Stacked Bars */
    .bars-wrap{display:flex;align-items:flex-end;gap:12px;height:164px;padding:12px 6px 2px}
    .bar-col{
      flex:1;display:flex;flex-direction:column;align-items:center;height:100%;
      justify-content:flex-end;gap:5px;background:transparent;border:0;padding:0;
      color:inherit;font:inherit;cursor:pointer;border-radius:4px;min-width:0
    }
    .bar-col:hover .bar-m{color:var(--primary)}
    .bar-col.active .bar-stack{outline:2px solid var(--primary);outline-offset:2px}
    .bar-top{font-size:11px;font-weight:700;color:var(--muted);white-space:nowrap}
    .bar-stack{width:100%;max-width:56px;min-height:8px;display:flex;flex-direction:column;justify-content:flex-end;border-radius:4px 4px 0 0;overflow:hidden;background:var(--soft)}
    .bar-div{background:var(--bad)}
    .bar-ok{background:var(--ok)}
    .bar-m{font-size:12px;font-weight:700;color:var(--ink)}
    .legend{display:flex;flex-wrap:wrap;gap:12px;font-size:12px;color:var(--muted);margin-top:8px}
    .sw{display:inline-block;width:10px;height:10px;border-radius:2px;margin-right:5px;vertical-align:-1px}

    /* Donut */
    .donut-wrap{display:flex;align-items:center;gap:16px;flex-wrap:wrap}
    .donut-legend{display:grid;gap:7px;font-size:12.5px;flex:1;min-width:150px}
    .donut-btn{
      display:flex;align-items:center;justify-content:space-between;gap:8px;
      background:transparent;border:1px solid transparent;border-radius:var(--radius);
      padding:4px 6px;color:var(--ink);font:inherit;cursor:pointer;text-align:left
    }
    .donut-btn:hover{background:var(--soft);border-color:var(--line)}

    /* Horizontal Bars (Divergences & Supplier Risk) */
    .hbars{display:grid;gap:8px}
    .hbar{
      display:block;width:100%;background:transparent;border:0;padding:2px 0;
      color:inherit;font:inherit;text-align:left;cursor:pointer
    }
    .hbar:hover .hbar-lbl{color:var(--primary)}
    .hbar-top{display:flex;justify-content:space-between;align-items:baseline;gap:8px;font-size:12px;margin-bottom:3px}
    .hbar-lbl{color:var(--ink);overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
    .hbar-track{height:7px;background:var(--soft);border-radius:99px;overflow:hidden}
    .hbar-fill{height:100%;border-radius:99px}

    /* Tax Summary Tiles */
    .tax-grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:8px}
    .tax-tile{background:var(--soft);border:1px solid var(--line);border-radius:var(--radius);padding:9px 11px}
    .tax-tile .lbl{font-size:11.5px;color:var(--muted)}
    .tax-tile .val{font-size:14.5px;font-weight:800;margin-top:2px;white-space:nowrap}
    .cfop-row{display:flex;flex-wrap:wrap;gap:6px;margin-top:11px;padding-top:10px;border-top:1px solid var(--line)}
    .chip{
      display:inline-flex;align-items:center;gap:5px;padding:3px 9px;border-radius:999px;
      background:var(--soft);border:1px solid var(--line);font-size:11.5px;color:var(--muted);font-weight:600
    }
    .chip strong{color:var(--ink)}

    /* Badges */
    .badge{display:inline-block;padding:2px 8px;border-radius:999px;font-size:11.5px;font-weight:700;white-space:nowrap}
    .badge.ok{background:var(--ok-bg);color:var(--ok)}
    .badge.bad{background:var(--bad-bg);color:var(--bad)}
    .badge.warn{background:var(--warn-bg);color:var(--warn)}

    /* Master-Detail Notas x Pedidos */
    .split{display:grid;grid-template-columns:1.05fr 1.15fr;gap:12px;align-items:start}
    .table-card{padding:0;overflow:hidden}
    .table-scroll{max-height:560px;overflow:auto}
    table{width:100%;border-collapse:collapse;font-size:12px}
    thead th{
      position:sticky;top:0;background:var(--soft);color:var(--muted);text-align:left;
      padding:8px 10px;border-bottom:1px solid var(--line);font-weight:700;white-space:nowrap;z-index:1
    }
    tbody td{padding:8px 10px;border-bottom:1px solid var(--line);vertical-align:top}
    .num{text-align:right;white-space:nowrap}
    .row-item{cursor:pointer;transition:background .1s}
    .row-item:hover{background:#1B222C}
    .row-item.selected{background:var(--soft);box-shadow:inset 3px 0 0 var(--primary)}
    .cell-bad{background:var(--bad-bg);color:var(--bad);font-weight:800}
    .muted{color:var(--muted)}
    .div-tags{display:flex;flex-wrap:wrap;gap:6px;margin:8px 0 10px}
    .fin-grid{display:grid;grid-template-columns:repeat(6,minmax(0,1fr));gap:6px;margin-top:10px}
    .fin-box{background:var(--soft);border:1px solid var(--line);border-radius:var(--radius);padding:6px 8px}
    .fin-box .lbl{font-size:11px;color:var(--muted)}
    .fin-box .val{font-size:12.5px;font-weight:800;white-space:nowrap}
    .key-box{margin-top:10px;padding:9px 11px;background:var(--soft);border:1px solid var(--line);border-radius:var(--radius);font-size:12px}
    details{margin-top:10px;border:1px solid var(--line);border-radius:var(--radius);background:var(--bg)}
    summary{cursor:pointer;padding:8px 10px;font-size:12px;font-weight:700;color:var(--primary)}
    pre.code{
      margin:0;padding:12px;background:var(--bg);color:var(--ink);
      border-top:1px solid var(--line);overflow:auto;font-size:12px;line-height:1.45;max-height:360px
    }
    pre.code-box{
      margin:0;padding:12px;background:var(--soft);color:var(--ink);
      border:1px solid var(--line);border-radius:var(--radius);overflow:auto;font-size:12px;line-height:1.45;max-height:400px
    }

    /* Validator */
    .sample-row{display:flex;flex-wrap:wrap;gap:6px;margin-top:8px}
    .val-out{margin-top:10px;padding:10px 12px;border-radius:var(--radius);border:1px solid var(--line);background:var(--soft);font-size:12.5px}
    .val-out.ok{border-color:var(--ok);background:var(--ok-bg)}
    .val-out.bad{border-color:var(--bad);background:var(--bad-bg)}
    .textarea-dark{width:100%;min-height:190px;resize:vertical;line-height:1.4}
    .check-list{display:grid;gap:6px;margin-top:10px}
    .check-item{display:flex;justify-content:space-between;align-items:center;gap:10px;padding:7px 10px;border-radius:var(--radius);background:var(--soft);border:1px solid var(--line);font-size:12.5px}

    /* Architecture cards */
    .arch-grid{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:10px;margin-bottom:12px}
    .arch-box{background:var(--soft);border:1px solid var(--line);border-left:3px solid var(--primary);border-radius:var(--radius);padding:10px 12px}
    .arch-box strong{display:block;font-size:12.5px;margin-bottom:3px}
    .arch-box p{margin:0;font-size:12px;color:var(--muted)}

    footer{max-width:1320px;margin:0 auto;padding:0 18px 28px;font-size:12px;color:var(--muted);display:flex;flex-wrap:wrap;justify-content:space-between;gap:8px}

    @media (max-width:1120px){
      .kpis{grid-template-columns:repeat(3,minmax(0,1fr))}
      .row-3{grid-template-columns:1fr 1fr}
      .fin-grid{grid-template-columns:repeat(3,minmax(0,1fr))}
    }
    @media (max-width:960px){
      .split,.row-2,.row-3,.arch-grid{grid-template-columns:1fr}
      .tax-grid{grid-template-columns:repeat(2,minmax(0,1fr))}
    }
    @media (max-width:680px){
      .kpis{grid-template-columns:repeat(2,minmax(0,1fr))}
      .fin-grid{grid-template-columns:repeat(2,minmax(0,1fr))}
      .ribbon-inner,.shell{padding-left:12px;padding-right:12px}
    }
  </style>
</head>
<body>
  <header class="ribbon">
    <div class="ribbon-inner">
      <div class="brand">
        <span class="brand-dot" aria-hidden="true"></span>
        <h1>Conciliador de NF-e &amp; Pedidos</h1>
        <span class="brand-meta mono">Java 21 · XXE Off · __TOTAL_NF__ NF-es</span>
        <span class="brand-links">
          <a href="https://morgadoxss.github.io/portfolio/">← Portfólio</a>
          <a href="https://github.com/Morgadoxss/conciliador-nfe-java" target="_blank" rel="noreferrer">GitHub ↗</a>
        </span>
      </div>
      <nav class="tabs" role="tablist" aria-label="Seções do painel">
        <button type="button" class="tab" role="tab" id="tab-btn-overview" data-tab="overview" aria-selected="true" aria-controls="panel-overview">Visão Geral</button>
        <button type="button" class="tab" role="tab" id="tab-btn-notas" data-tab="notas" aria-selected="false" aria-controls="panel-notas">Notas × Pedidos (__TOTAL_NF__)</button>
        <button type="button" class="tab" role="tab" id="tab-btn-validator" data-tab="validator" aria-selected="false" aria-controls="panel-validator">Validador ao Vivo</button>
        <button type="button" class="tab" role="tab" id="tab-btn-sql" data-tab="sql" aria-selected="false" aria-controls="panel-sql">Motor Java &amp; SQL</button>
      </nav>
    </div>
  </header>

  <main class="shell">
    <!-- TAB 1: VISÃO GERAL -->
    <section id="panel-overview" role="tabpanel" aria-labelledby="tab-btn-overview">
      <div class="filter-bar">
        <select id="ov-mes" aria-label="Filtrar por mês"><option value="">Todos · Jul–Dez 2026</option></select>
        <select id="ov-forn" aria-label="Filtrar por fornecedor"><option value="">Todos os fornecedores</option></select>
        <select id="ov-status" aria-label="Filtrar por status">
          <option value="">Todos status</option>
          <option value="Conferida">Conferida</option>
          <option value="Divergente">Divergente</option>
          <option value="Pendente">Pendente</option>
        </select>
        <button type="button" class="btn" id="ov-clear">Limpar</button>
        <span class="spacer"></span>
        <button type="button" class="btn primary" id="ov-csv">Exportar CSV</button>
        <button type="button" class="btn" id="ov-sql">Baixar SQL</button>
      </div>

      <div class="kpis" id="ov-kpis"></div>

      <div class="row-3">
        <div class="card">
          <div class="card-title">
            <span>Evolução mensal</span>
            <span class="card-hint">Conferido × Retido/Pend.</span>
          </div>
          <div class="bars-wrap" id="ov-monthly"></div>
          <div class="legend">
            <span><span class="sw" style="background:var(--ok)"></span>Conferido</span>
            <span><span class="sw" style="background:var(--bad)"></span>Divergente / Pendente</span>
          </div>
        </div>

        <div class="card">
          <div class="card-title">
            <span>Conformidade do lote</span>
            <span class="card-hint">Clique para filtrar</span>
          </div>
          <div class="donut-wrap" id="ov-donut"></div>
        </div>

        <div class="card">
          <div class="card-title">
            <span>Tipos de divergência</span>
            <span class="card-hint">Ocorrências</span>
          </div>
          <div class="hbars" id="ov-divs"></div>
        </div>
      </div>

      <div class="row-2">
        <div class="card">
          <div class="card-title">
            <span>Ranking de risco por fornecedor</span>
            <span class="card-hint">% divergente (div/tot)</span>
          </div>
          <div class="hbars" id="ov-risk"></div>
        </div>

        <div class="card">
          <div class="card-title">
            <span>Resumo tributário e operação</span>
            <span class="card-hint">BigDecimal · ICMSTot</span>
          </div>
          <div class="tax-grid" id="ov-tax"></div>
          <div class="cfop-row" id="ov-cfop"></div>
        </div>
      </div>
    </section>

    <!-- TAB 2: NOTAS x PEDIDOS -->
    <section id="panel-notas" role="tabpanel" aria-labelledby="tab-btn-notas" class="hidden">
      <div class="filter-bar">
        <input id="nf-search" type="search" placeholder="Buscar NF, fornecedor, pedido, CNPJ ou SKU..." aria-label="Buscar notas" />
        <select id="nf-status" aria-label="Status">
          <option value="">Todos status</option>
          <option value="Conferida">Conferida</option>
          <option value="Divergente">Divergente</option>
          <option value="Pendente">Pendente</option>
        </select>
        <select id="nf-mes" aria-label="Mês"><option value="">Todos meses</option></select>
        <select id="nf-forn" aria-label="Fornecedor"><option value="">Todos fornecedores</option></select>
        <select id="nf-cfop" aria-label="CFOP"><option value="">Todos CFOPs</option></select>
        <select id="nf-div" aria-label="Divergência"><option value="">Todas divergências</option></select>
        <button type="button" class="btn" id="nf-clear">Limpar</button>
        <span class="count-pill tabular" id="nf-count"></span>
      </div>

      <div class="split">
        <div class="card table-card">
          <div class="table-scroll">
            <table>
              <thead>
                <tr>
                  <th>NF / Data</th>
                  <th>Fornecedor / Pedido</th>
                  <th class="num">Valor NF</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody id="nf-tbody"></tbody>
            </table>
          </div>
        </div>

        <div class="card" id="nf-inspector"></div>
      </div>
    </section>

    <!-- TAB 3: VALIDADOR AO VIVO -->
    <section id="panel-validator" role="tabpanel" aria-labelledby="tab-btn-validator" class="hidden">
      <div class="row-2">
        <div class="card">
          <div class="card-title">
            <span>Validador de CNPJ (Módulo 11)</span>
            <span class="card-hint mono">pesos 5..2 / 6..2</span>
          </div>
          <input id="val-cnpj" class="input-dark mono" style="width:100%" value="11.222.333/0001-81" aria-label="CNPJ para validar" />
          <div class="sample-row">
            <button type="button" class="btn" data-cnpj="22.333.444/0001-81">Válido (SP)</button>
            <button type="button" class="btn" data-cnpj="88.999.111/0001-02">Válido (MG)</button>
            <button type="button" class="btn" data-cnpj="11.222.333/0001-80">DV inválido</button>
            <button type="button" class="btn" data-cnpj="00.000.000/0000-00">Repetido</button>
          </div>
          <div id="val-cnpj-out" class="val-out"></div>
        </div>

        <div class="card">
          <div class="card-title">
            <span>Decodificador de Chave NF-e (44 dígitos)</span>
            <span class="card-hint mono">Mod-11 · 2..9</span>
          </div>
          <input id="val-key" class="input-dark mono" style="width:100%" aria-label="Chave NF-e de 44 dígitos" />
          <div class="sample-row">
            <button type="button" class="btn" id="btn-key-ok">Chave válida (#1001)</button>
            <button type="button" class="btn" id="btn-key-bad">Chave inválida (#1024)</button>
          </div>
          <div id="val-key-out" class="val-out"></div>
        </div>
      </div>

      <div class="card">
        <div class="card-title">
          <span>Auditor rápido de XML NF-e no navegador</span>
          <span class="card-hint">DOMParser local · nenhum dado sai da máquina</span>
        </div>
        <textarea id="val-xml" class="textarea-dark mono" aria-label="XML NF-e para auditar"></textarea>
        <div class="sample-row" style="margin-top:10px">
          <button type="button" class="btn primary" id="btn-audit-xml">Auditar XML</button>
          <button type="button" class="btn" id="btn-load-ok">Carregar XML válido</button>
          <button type="button" class="btn" id="btn-load-bad">Carregar XML com erro de total</button>
        </div>
        <div id="val-xml-out" class="check-list"></div>
      </div>
    </section>

    <!-- TAB 4: MOTOR JAVA & SQL -->
    <section id="panel-sql" role="tabpanel" aria-labelledby="tab-btn-sql" class="hidden">
      <div class="filter-bar">
        <button type="button" class="btn primary" id="sql-dl-csv">Exportar CSV (Excel)</button>
        <button type="button" class="btn" id="sql-dl-sql">Baixar conciliacao.sql</button>
        <button type="button" class="btn" id="sql-dl-json">Baixar conciliacao.json</button>
        <button type="button" class="btn" id="sql-copy">Copiar SQL</button>
        <span id="sql-copied" class="count-pill"></span>
      </div>

      <div class="arch-grid">
        <div class="arch-box">
          <strong class="mono">XmlNfeParser.java</strong>
          <p>DOM XML com <code>FEATURE_SECURE_PROCESSING</code>, <code>disallow-doctype-decl</code> (XXE off), leitura de múltiplos <code>&lt;det&gt;</code>, ICMS e IPI.</p>
        </div>
        <div class="arch-box">
          <strong class="mono">ConciliadorService.java</strong>
          <p>Cruza cada item do XML com as linhas do pedido em <code>pedidos.csv</code> via <code>BigDecimal</code>, tolerância de 2% no preço e fechamento com IPI/frete.</p>
        </div>
        <div class="arch-box">
          <strong class="mono">CnpjValidator &amp; HttpServer</strong>
          <p>Módulo 11 para CNPJ (14 díg.) e chave NF-e (44 díg.), servidor nativo <code>/api/conciliacao</code> e zero dependências externas (JDK 21).</p>
        </div>
      </div>

      <div class="card">
        <div class="card-title">
          <span>Preview SQL — PostgreSQL / SQLite</span>
          <span class="card-hint mono">CREATE TABLE + primeiros 12 INSERTs</span>
        </div>
        <pre id="sql-preview" class="code-box mono"></pre>
      </div>
    </section>
  </main>

  <footer>
    <span>Dados 100% fictícios para demonstração técnica (CNPJs, fornecedores, pedidos e valores sintéticos).</span>
    <span class="mono">Java 21 · zero deps · ReportExporter.java</span>
  </footer>

  <script>
    const DATA = __DATA_JSON__;
    const MONTH_LABEL = {
      '2026-07':'Jul','2026-08':'Ago','2026-09':'Set',
      '2026-10':'Out','2026-11':'Nov','2026-12':'Dez'
    };
    const UF_MAP = {
      '11':'RO','12':'AC','13':'AM','14':'RR','15':'PA','16':'AP','17':'TO',
      '21':'MA','22':'PI','23':'CE','24':'RN','25':'PB','26':'PE','27':'AL','28':'SE','29':'BA',
      '31':'MG','32':'ES','33':'RJ','35':'SP','41':'PR','42':'SC','43':'RS',
      '50':'MS','51':'MT','52':'GO','53':'DF'
    };

    const brl = new Intl.NumberFormat('pt-BR', { style:'currency', currency:'BRL' });
    const numFmt = new Intl.NumberFormat('pt-BR', { minimumFractionDigits:0, maximumFractionDigits:2 });
    const fmtBRL = v => brl.format(Number(v || 0));
    const fmtK = v => {
      const n = Number(v || 0);
      if (Math.abs(n) >= 1000000) return 'R$ ' + (n / 1000000).toFixed(2).replace('.', ',') + 'M';
      return 'R$ ' + (n / 1000).toFixed(1).replace('.', ',') + 'k';
    };
    const esc = s => String(s ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
    const badgeCls = st => st === 'Conferida' ? 'ok' : st === 'Divergente' ? 'bad' : 'warn';

    const state = {
      tab: 'overview',
      ovMes: '', ovForn: '', ovStatus: '',
      nfSearch: '', nfStatus: '', nfMes: '', nfForn: '', nfCfop: '', nfDiv: '',
      selectedNf: DATA[0] ? DATA[0].numero : ''
    };

    /* ================= TABS ================= */
    const TAB_IDS = ['overview', 'notas', 'validator', 'sql'];
    function setTab(id) {
      if (!TAB_IDS.includes(id)) id = 'overview';
      state.tab = id;
      TAB_IDS.forEach(t => {
        const btn = document.getElementById('tab-btn-' + t);
        const panel = document.getElementById('panel-' + t);
        btn.setAttribute('aria-selected', String(t === id));
        panel.classList.toggle('hidden', t !== id);
      });
      if (id === 'notas') renderNotas();
      if (id === 'validator') { runCnpjCheck(); runKeyCheck(); }
      if (id === 'sql') renderSqlPreview();
    }
    document.querySelectorAll('[data-tab]').forEach(btn => {
      btn.addEventListener('click', () => setTab(btn.dataset.tab));
      btn.addEventListener('keydown', e => {
        const idx = TAB_IDS.indexOf(btn.dataset.tab);
        if (e.key === 'ArrowRight') { const nxt = TAB_IDS[(idx + 1) % TAB_IDS.length]; setTab(nxt); document.getElementById('tab-btn-' + nxt).focus(); }
        if (e.key === 'ArrowLeft') { const prv = TAB_IDS[(idx - 1 + TAB_IDS.length) % TAB_IDS.length]; setTab(prv); document.getElementById('tab-btn-' + prv).focus(); }
      });
    });

    /* ================= POPULATE FILTERS ================= */
    function fillSelect(el, items, firstText, labelFn) {
      el.innerHTML = `<option value="">${esc(firstText)}</option>` +
        items.map(v => `<option value="${esc(v)}">${esc(labelFn ? labelFn(v) : v)}</option>`).join('');
    }
    const ALL_MONTHS = [...new Set(DATA.map(r => r.mes))].sort();
    const ALL_FORNS = [...new Set(DATA.map(r => r.fornecedor))].sort((a,b) => a.localeCompare(b, 'pt-BR'));
    const ALL_CFOPS = [...new Set(DATA.map(r => r.cfop).filter(Boolean))].sort();
    const ALL_DIVS = [...new Set(DATA.flatMap(r => r.divergencias))].sort((a,b) => a.localeCompare(b, 'pt-BR'));

    fillSelect(document.getElementById('ov-mes'), ALL_MONTHS, 'Todos · Jul–Dez 2026', m => (MONTH_LABEL[m] || m) + ' 2026');
    fillSelect(document.getElementById('ov-forn'), ALL_FORNS, 'Todos os ' + ALL_FORNS.length + ' fornecedores');
    fillSelect(document.getElementById('nf-mes'), ALL_MONTHS, 'Todos meses', m => (MONTH_LABEL[m] || m) + ' 2026');
    fillSelect(document.getElementById('nf-forn'), ALL_FORNS, 'Todos fornecedores');
    fillSelect(document.getElementById('nf-cfop'), ALL_CFOPS, 'Todos CFOPs', c => 'CFOP ' + c);
    fillSelect(document.getElementById('nf-div'), ALL_DIVS, 'Todas divergências');

    /* ================= TAB 1: VISÃO GERAL ================= */
    function getOvRows() {
      return DATA.filter(r =>
        (!state.ovMes || r.mes === state.ovMes) &&
        (!state.ovForn || r.fornecedor === state.ovForn) &&
        (!state.ovStatus || r.status === state.ovStatus)
      );
    }

    function renderOverview() {
      const rows = getOvRows();
      const total = rows.length;
      const itemsCount = rows.reduce((a,r) => a + r.itens.length, 0);
      const sumNf = rows.reduce((a,r) => a + r.vNf, 0);
      const sumProd = rows.reduce((a,r) => a + r.vProd, 0);
      const sumIcms = rows.reduce((a,r) => a + r.vIcms, 0);
      const sumIpi = rows.reduce((a,r) => a + r.vIpi, 0);
      const sumFrete = rows.reduce((a,r) => a + r.vFrete, 0);
      const sumDesc = rows.reduce((a,r) => a + r.vDesc, 0);
      const okRows = rows.filter(r => r.status === 'Conferida');
      const divRows = rows.filter(r => r.status === 'Divergente');
      const pendRows = rows.filter(r => r.status === 'Pendente');
      const retido = divRows.reduce((a,r) => a + r.vNf, 0);
      const confPct = total ? Math.round(okRows.length / total * 100) : 0;
      const periodLbl = state.ovMes ? (MONTH_LABEL[state.ovMes] || state.ovMes) + ' 2026' : 'Jul – Dez 2026';

      const kpis = [
        ['Notas auditadas', total, `${itemsCount} itens XML`, ''],
        ['Valor auditado', fmtK(sumNf), periodLbl, ''],
        ['Conformidade', confPct + '%', `${okRows.length} conferidas`, 'ok'],
        ['Valor retido', fmtK(retido), `${divRows.length} divergentes`, 'bad'],
        ['ICMS + IPI', fmtK(sumIcms + sumIpi), `Frete: ${fmtK(sumFrete)}`, 'warn'],
        ['Sem pedido', pendRows.length, 'Aguardando vínculo', 'warn']
      ];
      document.getElementById('ov-kpis').innerHTML = kpis.map(([l,v,s,cls]) => `
        <div class="kpi ${cls}">
          <div class="kpi-lbl">${esc(l)}</div>
          <div class="kpi-val tabular">${esc(v)}</div>
          <div class="kpi-sub">${esc(s)}</div>
        </div>`).join('');

      // Monthly stacked bars (always show all 6 months from current forn/status filter)
      const baseMonthRows = DATA.filter(r =>
        (!state.ovForn || r.fornecedor === state.ovForn) &&
        (!state.ovStatus || r.status === state.ovStatus)
      );
      const mStats = ALL_MONTHS.map(m => {
        const mr = baseMonthRows.filter(r => r.mes === m);
        const ok = mr.filter(r => r.status === 'Conferida').reduce((a,r) => a + r.vNf, 0);
        const div = mr.filter(r => r.status !== 'Conferida').reduce((a,r) => a + r.vNf, 0);
        return { m, label: MONTH_LABEL[m] || m, ok, div, tot: ok + div };
      });
      const maxM = Math.max(...mStats.map(x => x.tot), 1);
      document.getElementById('ov-monthly').innerHTML = mStats.map(x => {
        const h = x.tot ? Math.max(8, Math.round(x.tot / maxM * 100)) : 4;
        const okFlex = x.ok || 0.001;
        const divFlex = x.div || 0.001;
        const act = state.ovMes === x.m ? 'active' : '';
        return `<button type="button" class="bar-col ${act}" data-pick-mes="${x.m}" title="${x.label}: ${fmtBRL(x.tot)}">
          <span class="bar-top tabular">${x.tot ? fmtK(x.tot).replace('R$ ','') : '0'}</span>
          <span class="bar-stack" style="height:${h}%">
            ${x.div ? `<span class="bar-div" style="flex:${divFlex}"></span>` : ''}
            ${x.ok ? `<span class="bar-ok" style="flex:${okFlex}"></span>` : ''}
          </span>
          <span class="bar-m">${x.label}</span>
        </button>`;
      }).join('');
      document.querySelectorAll('[data-pick-mes]').forEach(b => b.addEventListener('click', () => {
        state.ovMes = state.ovMes === b.dataset.pickMes ? '' : b.dataset.pickMes;
        document.getElementById('ov-mes').value = state.ovMes;
        renderOverview();
      }));

      // Donut SVG
      const pOk = total ? okRows.length / total : 0;
      const pDiv = total ? divRows.length / total : 0;
      const pPen = total ? pendRows.length / total : 0;
      const C = 2 * Math.PI * 44;
      document.getElementById('ov-donut').innerHTML = `
        <svg viewBox="0 0 110 110" width="126" height="126" role="img" aria-label="Conformidade do lote">
          <circle cx="55" cy="55" r="44" fill="none" stroke="var(--soft)" stroke-width="15"/>
          <circle cx="55" cy="55" r="44" fill="none" stroke="var(--ok)" stroke-width="15" stroke-dasharray="${pOk*C} ${C}" transform="rotate(-90 55 55)"/>
          <circle cx="55" cy="55" r="44" fill="none" stroke="var(--bad)" stroke-width="15" stroke-dasharray="${pDiv*C} ${C}" stroke-dashoffset="${-pOk*C}" transform="rotate(-90 55 55)"/>
          <circle cx="55" cy="55" r="44" fill="none" stroke="var(--warn)" stroke-width="15" stroke-dasharray="${pPen*C} ${C}" stroke-dashoffset="${-(pOk+pDiv)*C}" transform="rotate(-90 55 55)"/>
          <text x="55" y="53" text-anchor="middle" font-size="20" font-weight="800" fill="var(--ink)">${total}</text>
          <text x="55" y="69" text-anchor="middle" font-size="11.5" fill="var(--muted)">NF-es</text>
        </svg>
        <div class="donut-legend">
          <button type="button" class="donut-btn" data-jump-st="Conferida"><span><span class="sw" style="background:var(--ok)"></span>Conferidas</span><span class="tabular"><strong>${okRows.length}</strong> (${Math.round(pOk*100)}%)</span></button>
          <button type="button" class="donut-btn" data-jump-st="Divergente"><span><span class="sw" style="background:var(--bad)"></span>Divergentes</span><span class="tabular"><strong>${divRows.length}</strong> (${Math.round(pDiv*100)}%)</span></button>
          <button type="button" class="donut-btn" data-jump-st="Pendente"><span><span class="sw" style="background:var(--warn)"></span>Pendentes</span><span class="tabular"><strong>${pendRows.length}</strong> (${Math.round(pPen*100)}%)</span></button>
        </div>`;
      document.querySelectorAll('[data-jump-st]').forEach(b => b.addEventListener('click', () => {
        state.nfStatus = b.dataset.jumpSt;
        state.nfMes = state.ovMes;
        state.nfForn = state.ovForn;
        state.nfDiv = '';
        syncNotaFilters();
        setTab('notas');
      }));

      // Divergence types
      const dMap = {};
      rows.forEach(r => r.divergencias.forEach(d => dMap[d] = (dMap[d] || 0) + 1));
      const dArr = Object.entries(dMap).sort((a,b) => b[1] - a[1]);
      const maxD = Math.max(...dArr.map(x => x[1]), 1);
      document.getElementById('ov-divs').innerHTML = dArr.length ? dArr.map(([k,v]) => `
        <button type="button" class="hbar" data-jump-div="${esc(k)}">
          <div class="hbar-top"><span class="hbar-lbl" title="${esc(k)}">${esc(k)}</span><strong class="tabular">${v}</strong></div>
          <div class="hbar-track"><div class="hbar-fill" style="width:${(v/maxD*100).toFixed(1)}%;background:${k==='Pedido não localizado'?'var(--warn)':'var(--bad)'}"></div></div>
        </button>`).join('') : '<div class="muted" style="font-size:12px">Nenhuma divergência no filtro atual.</div>';
      document.querySelectorAll('[data-jump-div]').forEach(b => b.addEventListener('click', () => {
        state.nfDiv = b.dataset.jumpDiv;
        state.nfMes = state.ovMes;
        state.nfForn = state.ovForn;
        state.nfStatus = '';
        syncNotaFilters();
        setTab('notas');
      }));

      // Supplier risk ranking
      const fMap = {};
      rows.forEach(r => {
        if (!fMap[r.fornecedor]) fMap[r.fornecedor] = { tot:0, div:0, val:0 };
        fMap[r.fornecedor].tot++;
        fMap[r.fornecedor].val += r.vNf;
        if (r.status === 'Divergente') fMap[r.fornecedor].div++;
      });
      const rArr = Object.entries(fMap)
        .map(([k,v]) => ({ k, pct: Math.round(v.div / v.tot * 100), div: v.div, tot: v.tot, val: v.val }))
        .sort((a,b) => b.pct - a.pct || b.div - a.div || b.val - a.val);
      document.getElementById('ov-risk').innerHTML = rArr.map(r => {
        const col = r.pct >= 40 ? 'var(--bad)' : r.pct >= 20 ? 'var(--warn)' : 'var(--ok)';
        return `<button type="button" class="hbar" data-pick-forn="${esc(r.k)}">
          <div class="hbar-top">
            <span class="hbar-lbl">${esc(r.k)}</span>
            <span class="tabular" style="white-space:nowrap"><strong>${r.pct}%</strong> <span class="muted">(${r.div}/${r.tot} · ${fmtK(r.val)})</span></span>
          </div>
          <div class="hbar-track"><div class="hbar-fill" style="width:${r.pct}%;background:${col}"></div></div>
        </button>`;
      }).join('');
      document.querySelectorAll('[data-pick-forn]').forEach(b => b.addEventListener('click', () => {
        state.ovForn = state.ovForn === b.dataset.pickForn ? '' : b.dataset.pickForn;
        document.getElementById('ov-forn').value = state.ovForn;
        renderOverview();
      }));

      // Tax & CFOP summary
      const ticket = total ? sumNf / total : 0;
      document.getElementById('ov-tax').innerHTML = [
        ['Produtos (vProd)', fmtK(sumProd)],
        ['ICMS destacado', fmtK(sumIcms)],
        ['IPI total', fmtK(sumIpi)],
        ['Frete total', fmtK(sumFrete)],
        ['Descontos (vDesc)', fmtK(sumDesc)],
        ['Ticket médio NF-e', fmtK(ticket)]
      ].map(([l,v]) => `<div class="tax-tile"><div class="lbl">${esc(l)}</div><div class="val tabular">${esc(v)}</div></div>`).join('');

      const cMap = {};
      rows.forEach(r => r.itens.forEach(it => { if (it.cfop) cMap[it.cfop] = (cMap[it.cfop] || 0) + 1; }));
      document.getElementById('ov-cfop').innerHTML = Object.entries(cMap).sort((a,b) => b[1] - a[1])
        .map(([cf,qt]) => `<span class="chip mono">CFOP <strong>${esc(cf)}</strong> · ${qt} it.</span>`).join('');
    }

    document.getElementById('ov-mes').addEventListener('change', e => { state.ovMes = e.target.value; renderOverview(); });
    document.getElementById('ov-forn').addEventListener('change', e => { state.ovForn = e.target.value; renderOverview(); });
    document.getElementById('ov-status').addEventListener('change', e => { state.ovStatus = e.target.value; renderOverview(); });
    document.getElementById('ov-clear').addEventListener('click', () => {
      state.ovMes = ''; state.ovForn = ''; state.ovStatus = '';
      document.getElementById('ov-mes').value = '';
      document.getElementById('ov-forn').value = '';
      document.getElementById('ov-status').value = '';
      renderOverview();
    });

    /* ================= TAB 2: NOTAS x PEDIDOS ================= */
    function syncNotaFilters() {
      document.getElementById('nf-search').value = state.nfSearch;
      document.getElementById('nf-status').value = state.nfStatus;
      document.getElementById('nf-mes').value = state.nfMes;
      document.getElementById('nf-forn').value = state.nfForn;
      document.getElementById('nf-cfop').value = state.nfCfop;
      document.getElementById('nf-div').value = state.nfDiv;
    }

    function buildXmlPreview(nf) {
      const dets = nf.itens.map((it, idx) => `    <det nItem="${idx+1}">
      <prod><cProd>${it.codigo}</cProd><xProd>${it.descricao}</xProd><NCM>${it.ncm}</NCM><CFOP>${it.cfop}</CFOP><qCom>${it.qtd.toFixed(2)}</qCom><vUnCom>${it.unit.toFixed(2)}</vUnCom><vProd>${it.total.toFixed(2)}</vProd></prod>
      <imposto><ICMS><pICMS>${it.pIcms.toFixed(2)}</pICMS><vICMS>${it.vIcms.toFixed(2)}</vICMS></ICMS><IPI><pIPI>${it.pIpi.toFixed(2)}</pIPI><vIPI>${it.vIpi.toFixed(2)}</vIPI></IPI></imposto>
    </det>`).join('\\n');
      return `<nfeProc versao="4.00">\\n  <infNFe Id="NFe${nf.chave}">\\n    <ide><nNF>${nf.numero}</nNF><serie>${nf.serie}</serie><dhEmi>${nf.emissao}</dhEmi></ide>\\n    <emit><CNPJ>${nf.cnpjRaw}</CNPJ><xNome>${nf.fornecedor}</xNome></emit>\\n${dets}\\n    <ICMSTot><vProd>${nf.vProd.toFixed(2)}</vProd><vIPI>${nf.vIpi.toFixed(2)}</vIPI><vFrete>${nf.vFrete.toFixed(2)}</vFrete><vDesc>${nf.vDesc.toFixed(2)}</vDesc><vNF>${nf.vNf.toFixed(2)}</vNF></ICMSTot>\\n  </infNFe>\\n</nfeProc>`;
    }

    function renderInspector(nf) {
      const el = document.getElementById('nf-inspector');
      if (!nf) {
        el.innerHTML = '<div class="muted" style="padding:18px;font-size:13px">Nenhuma nota corresponde aos filtros atuais.</div>';
        return;
      }
      const ufCode = nf.chave.slice(0,2);
      const ufName = UF_MAP[ufCode] || ufCode;
      const divHtml = nf.divergencias.length
        ? `<div class="div-tags">${nf.divergencias.map(d => `<span class="badge ${d==='Pedido não localizado'?'warn':'bad'}">${esc(d)}</span>`).join('')}</div>`
        : '<div class="div-tags"><span class="badge ok">Todos os critérios conferidos</span></div>';

      const rowsHtml = nf.itens.map(it => {
        const qTxt = it.poQtd === null ? `— / ${numFmt.format(it.qtd)}` : `${numFmt.format(it.poQtd)} / ${numFmt.format(it.qtd)}`;
        const pTxt = it.poUnit === null ? `— / ${fmtBRL(it.unit)}` : `${fmtBRL(it.poUnit)} / ${fmtBRL(it.unit)}`;
        const iTxt = it.poIcms === null ? `— / ${it.pIcms.toFixed(0)}%` : `${it.poIcms.toFixed(0)}% / ${it.pIcms.toFixed(0)}%`;
        return `<tr>
          <td><strong>${esc(it.codigo)}</strong> ${esc(it.descricao)}<div class="mono muted" style="font-size:11px">NCM ${esc(it.ncm)} · CFOP ${esc(it.cfop)} · IPI ${it.pIpi.toFixed(2)}%</div></td>
          <td class="num tabular ${it.qtdDiv?'cell-bad':''}">${esc(qTxt)}</td>
          <td class="num tabular ${it.precoDiv?'cell-bad':''}">${esc(pTxt)}</td>
          <td class="num tabular ${it.icmsDiv?'cell-bad':''}">${esc(iTxt)}</td>
          <td class="num tabular"><strong>${fmtBRL(it.total)}</strong></td>
        </tr>`;
      }).join('');

      el.innerHTML = `
        <div style="display:flex;flex-wrap:wrap;justify-content:space-between;align-items:flex-start;gap:8px;padding-bottom:10px;border-bottom:1px solid var(--line)">
          <div>
            <div style="font-size:16px;font-weight:800">NF-e #${esc(nf.numero)} · ${esc(nf.fornecedor)}</div>
            <div class="mono muted" style="font-size:12px;margin-top:2px">CNPJ ${esc(nf.cnpj)} (${nf.cnpjValido?'DV válido':'DV INVÁLIDO'}) · ${esc(nf.pedido || 'SEM PEDIDO')} · ${esc(nf.emissao)}</div>
          </div>
          <span class="badge ${badgeCls(nf.status)}">${esc(nf.status)}</span>
        </div>
        ${divHtml}
        <div style="font-size:12px;font-weight:700;margin-bottom:6px">Comparativo item a item (Pedido / XML)</div>
        <div style="overflow-x:auto">
          <table>
            <thead>
              <tr>
                <th>Item</th>
                <th class="num">Qtd Ped/XML</th>
                <th class="num">Unit Ped/XML</th>
                <th class="num">ICMS %</th>
                <th class="num">Total XML</th>
              </tr>
            </thead>
            <tbody>${rowsHtml}</tbody>
          </table>
        </div>
        <div class="fin-grid">
          <div class="fin-box"><div class="lbl">vProd</div><div class="val tabular">${fmtBRL(nf.vProd)}</div></div>
          <div class="fin-box"><div class="lbl">vIPI</div><div class="val tabular">${fmtBRL(nf.vIpi)}</div></div>
          <div class="fin-box"><div class="lbl">vFrete</div><div class="val tabular">${fmtBRL(nf.vFrete)}</div></div>
          <div class="fin-box"><div class="lbl">vDesc</div><div class="val tabular">${fmtBRL(nf.vDesc)}</div></div>
          <div class="fin-box"><div class="lbl">vNF</div><div class="val tabular">${fmtBRL(nf.vNf)}</div></div>
          <div class="fin-box"><div class="lbl">Diferença</div><div class="val tabular" style="color:${Math.abs(nf.diff)>0.01?'var(--bad)':'var(--ok)'}">${fmtBRL(nf.diff)}</div></div>
        </div>
        <div class="key-box">
          <strong>Chave 44 díg. (${nf.chaveValida?'Mod-11 válido':'DV INVÁLIDO'}):</strong>
          <span class="mono" style="word-break:break-all">${esc(nf.chave)}</span><br/>
          <span class="muted">UF <strong>${esc(ufCode)}</strong> (${esc(ufName)}) · AAMM <strong>${esc(nf.chave.slice(2,6))}</strong> · Mod. <strong>${esc(nf.chave.slice(20,22))}</strong> · Série <strong>${esc(nf.chave.slice(22,25))}</strong> · Nº <strong>${esc(nf.chave.slice(25,34))}</strong> · DV <strong>${esc(nf.chave.slice(43))}</strong></span>
        </div>
        <details>
          <summary>Visualizar XML &lt;nfeProc&gt; (${esc(nf.arquivo)})</summary>
          <pre class="code mono">${esc(buildXmlPreview(nf))}</pre>
        </details>`;
    }

    function renderNotas() {
      const q = state.nfSearch.trim().toLowerCase();
      const rows = DATA.filter(r =>
        (!state.nfStatus || r.status === state.nfStatus) &&
        (!state.nfMes || r.mes === state.nfMes) &&
        (!state.nfForn || r.fornecedor === state.nfForn) &&
        (!state.nfCfop || r.itens.some(it => it.cfop === state.nfCfop)) &&
        (!state.nfDiv || r.divergencias.includes(state.nfDiv)) &&
        (!q || (r.numero + ' ' + r.fornecedor + ' ' + r.pedido + ' ' + r.cnpj + ' ' + r.itens.map(i => i.codigo + ' ' + i.descricao).join(' ')).toLowerCase().includes(q))
      );
      document.getElementById('nf-count').textContent = `${rows.length} de ${DATA.length} notas`;
      const selected = rows.find(r => r.numero === state.selectedNf) || rows[0] || null;
      if (selected) state.selectedNf = selected.numero;

      document.getElementById('nf-tbody').innerHTML = rows.map(r => `
        <tr class="row-item ${selected && selected.numero === r.numero ? 'selected' : ''}" data-nf="${esc(r.numero)}">
          <td><strong>#${esc(r.numero)}</strong><div class="muted">${MONTH_LABEL[r.mes] || r.mes} · ${r.itens.length} it.</div></td>
          <td>${esc(r.fornecedor)}<div class="muted" style="font-size:11.5px">${r.divergencias.length ? esc(r.divergencias.join(' · ')) : esc(r.pedido || 'OK')}</div></td>
          <td class="num tabular"><strong>${fmtBRL(r.vNf)}</strong></td>
          <td><span class="badge ${badgeCls(r.status)}">${esc(r.status)}</span></td>
        </tr>`).join('') || '<tr><td colspan="4" class="muted" style="padding:18px;text-align:center">Nenhuma nota encontrada.</td></tr>';

      document.querySelectorAll('[data-nf]').forEach(tr => tr.addEventListener('click', () => {
        state.selectedNf = tr.dataset.nf;
        renderNotas();
      }));
      renderInspector(selected);
    }

    document.getElementById('nf-search').addEventListener('input', e => { state.nfSearch = e.target.value; renderNotas(); });
    document.getElementById('nf-status').addEventListener('change', e => { state.nfStatus = e.target.value; renderNotas(); });
    document.getElementById('nf-mes').addEventListener('change', e => { state.nfMes = e.target.value; renderNotas(); });
    document.getElementById('nf-forn').addEventListener('change', e => { state.nfForn = e.target.value; renderNotas(); });
    document.getElementById('nf-cfop').addEventListener('change', e => { state.nfCfop = e.target.value; renderNotas(); });
    document.getElementById('nf-div').addEventListener('change', e => { state.nfDiv = e.target.value; renderNotas(); });
    document.getElementById('nf-clear').addEventListener('click', () => {
      state.nfSearch = ''; state.nfStatus = ''; state.nfMes = ''; state.nfForn = ''; state.nfCfop = ''; state.nfDiv = '';
      syncNotaFilters();
      renderNotas();
    });

    /* ================= TAB 3: VALIDADOR AO VIVO ================= */
    function mod11(str, weights) {
      let s = 0;
      for (let i = 0; i < weights.length; i++) s += Number(str[i]) * weights[i];
      const r = s % 11;
      return r < 2 ? 0 : 11 - r;
    }
    function checkCnpj(raw) {
      const c = String(raw || '').replace(/\\D/g, '');
      if (c.length !== 14) return { ok:false, msg:`Esperados 14 dígitos (recebido ${c.length}).` };
      if (/^(\\d)\\1+$/.test(c)) return { ok:false, msg:'Sequência com todos os dígitos repetidos é inválida.' };
      const d1 = mod11(c.slice(0,12), [5,4,3,2,9,8,7,6,5,4,3,2]);
      const d2 = mod11(c.slice(0,12) + d1, [6,5,4,3,2,9,8,7,6,5,4,3,2]);
      const ok = Number(c[12]) === d1 && Number(c[13]) === d2;
      return { ok, msg: ok ? `Válido · DV calculado ${d1}${d2} confere.` : `Inválido · DV esperado ${d1}${d2}, informado ${c.slice(12)}.` };
    }
    function checkKey(raw) {
      const k = String(raw || '').replace(/\\D/g, '');
      if (k.length !== 44) return { ok:false, msg:`Esperados 44 dígitos (recebido ${k.length}).` };
      let sum = 0, w = 2;
      for (let i = 42; i >= 0; i--) { sum += Number(k[i]) * w; w = w === 9 ? 2 : w + 1; }
      const r = sum % 11;
      const dv = r < 2 ? 0 : 11 - r;
      const ok = Number(k[43]) === dv;
      const uf = k.slice(0,2);
      return {
        ok,
        uf: `${uf} (${UF_MAP[uf] || '?'})`,
        aamm: k.slice(2,6),
        cnpj: k.slice(6,20),
        mod: k.slice(20,22),
        serie: k.slice(22,25),
        nnf: k.slice(25,34),
        msg: ok ? `Chave válida · DV ${dv} confere.` : `DV inválido · esperado ${dv}, informado ${k[43]}.`
      };
    }

    function runCnpjCheck() {
      const res = checkCnpj(document.getElementById('val-cnpj').value);
      const out = document.getElementById('val-cnpj-out');
      out.className = 'val-out ' + (res.ok ? 'ok' : 'bad');
      out.innerHTML = `<strong>${res.ok ? 'CNPJ VÁLIDO' : 'CNPJ INVÁLIDO'}</strong><div class="muted" style="margin-top:3px">${esc(res.msg)}</div>`;
    }
    function runKeyCheck() {
      const res = checkKey(document.getElementById('val-key').value);
      const out = document.getElementById('val-key-out');
      out.className = 'val-out ' + (res.ok ? 'ok' : 'bad');
      out.innerHTML = `<strong>${res.ok ? 'CHAVE VÁLIDA' : 'CHAVE INVÁLIDA'}</strong><div class="muted" style="margin-top:3px">${esc(res.msg)}</div>` +
        (res.uf ? `<div class="mono" style="margin-top:6px;font-size:12px">UF ${esc(res.uf)} · AAMM ${esc(res.aamm)} · Mod ${esc(res.mod)} · Série ${esc(res.serie)} · NF ${esc(res.nnf)}</div>` : '');
    }

    const SAMPLE_OK_XML = buildXmlPreview(DATA[0]);
    const SAMPLE_BAD_XML = buildXmlPreview(DATA.find(r => r.numero === '1011') || DATA[0]);
    document.getElementById('val-key').value = DATA[0].chave;
    document.getElementById('val-xml').value = SAMPLE_OK_XML;

    document.getElementById('val-cnpj').addEventListener('input', runCnpjCheck);
    document.getElementById('val-key').addEventListener('input', runKeyCheck);
    document.querySelectorAll('[data-cnpj]').forEach(b => b.addEventListener('click', () => {
      document.getElementById('val-cnpj').value = b.dataset.cnpj;
      runCnpjCheck();
    }));
    document.getElementById('btn-key-ok').addEventListener('click', () => {
      document.getElementById('val-key').value = DATA[0].chave;
      runKeyCheck();
    });
    document.getElementById('btn-key-bad').addEventListener('click', () => {
      const kBad = DATA.find(r => !r.chaveValida) || DATA[0];
      document.getElementById('val-key').value = kBad.chave;
      runKeyCheck();
    });

    function auditXmlSample() {
      const out = document.getElementById('val-xml-out');
      const xmlText = document.getElementById('val-xml').value;
      const doc = new DOMParser().parseFromString(xmlText, 'application/xml');
      if (doc.querySelector('parsererror')) {
        out.innerHTML = '<div class="check-item"><span class="badge bad">Erro</span><span>XML malformado.</span></div>';
        return;
      }
      const txt = (p, t) => { const e = p.getElementsByTagName(t)[0]; return e ? e.textContent.trim() : ''; };
      const num = (p, t) => Number(txt(p, t).replace(',', '.') || 0);
      const inf = doc.getElementsByTagName('infNFe')[0];
      const chave = txt(doc, 'chNFe') || (inf ? (inf.getAttribute('Id') || '').replace(/^NFe/, '') : '');
      const cnpj = txt(doc, 'CNPJ');
      const dets = [...doc.getElementsByTagName('det')];
      const sumProd = dets.reduce((a,d) => a + num(d, 'vProd'), 0);
      const sumIpi = dets.reduce((a,d) => a + num(d, 'vIPI'), 0);
      const tot = doc.getElementsByTagName('ICMSTot')[0] || doc;
      const vProd = num(tot, 'vProd');
      const vIpi = num(tot, 'vIPI');
      const vFrete = num(tot, 'vFrete');
      const vDesc = num(tot, 'vDesc');
      const vNf = num(tot, 'vNF');
      const esperado = vProd + vIpi + vFrete - vDesc;
      const checks = [
        ['CNPJ emitente (Módulo 11)', checkCnpj(cnpj).ok, cnpj || 'ausente'],
        ['Chave NF-e 44 dígitos (Módulo 11)', checkKey(chave).ok, chave.slice(-6) ? '...' + chave.slice(-6) : 'ausente'],
        ['Soma itens == ICMSTot/vProd', Math.abs(sumProd - vProd) <= 0.05, `${fmtBRL(sumProd)} × ${fmtBRL(vProd)}`],
        ['Fechamento vProd+vIPI+vFrete-vDesc == vNF', Math.abs(vNf - esperado) <= 0.05, `${fmtBRL(esperado)} × ${fmtBRL(vNf)}`]
      ];
      out.innerHTML = checks.map(([lbl, ok, detail]) => `
        <div class="check-item">
          <span><strong>${esc(lbl)}</strong> <span class="muted mono">${esc(detail)}</span></span>
          <span class="badge ${ok?'ok':'bad'}">${ok?'OK':'FALHOU'}</span>
        </div>`).join('');
    }
    document.getElementById('btn-audit-xml').addEventListener('click', auditXmlSample);
    document.getElementById('btn-load-ok').addEventListener('click', () => { document.getElementById('val-xml').value = SAMPLE_OK_XML; auditXmlSample(); });
    document.getElementById('btn-load-bad').addEventListener('click', () => { document.getElementById('val-xml').value = SAMPLE_BAD_XML; auditXmlSample(); });

    /* ================= TAB 4: SQL & EXPORTS ================= */
    const sqlEsc = s => "'" + String(s ?? '').replace(/'/g, "''") + "'";
    function buildSqlString(limit) {
      const ddl = [
        'CREATE TABLE IF NOT EXISTS nfe_conciliacao (',
        '  chave_acesso VARCHAR(44) PRIMARY KEY,',
        '  numero_nf VARCHAR(20) NOT NULL,',
        '  data_emissao DATE NOT NULL,',
        '  fornecedor VARCHAR(160) NOT NULL,',
        '  cnpj_emitente VARCHAR(14) NOT NULL,',
        '  numero_pedido VARCHAR(40),',
        '  qtd_itens INT NOT NULL,',
        '  valor_nf NUMERIC(14,2) NOT NULL,',
        '  icms_total NUMERIC(14,2) NOT NULL,',
        '  ipi_total NUMERIC(14,2) NOT NULL,',
        '  frete_total NUMERIC(14,2) NOT NULL,',
        '  diferenca_valor NUMERIC(14,2) NOT NULL,',
        '  status VARCHAR(20) NOT NULL,',
        '  cnpj_valido BOOLEAN NOT NULL,',
        '  chave_valida BOOLEAN NOT NULL,',
        '  divergencias TEXT',
        ');', ''
      ];
      const slice = limit ? DATA.slice(0, limit) : DATA;
      const ins = slice.map(r =>
        `INSERT INTO nfe_conciliacao VALUES (${sqlEsc(r.chave)}, ${sqlEsc(r.numero)}, ${sqlEsc(r.emissao)}, ${sqlEsc(r.fornecedor)}, ${sqlEsc(r.cnpjRaw)}, ${r.pedido ? sqlEsc(r.pedido) : 'NULL'}, ${r.itens.length}, ${r.vNf.toFixed(2)}, ${r.vIcms.toFixed(2)}, ${r.vIpi.toFixed(2)}, ${r.vFrete.toFixed(2)}, ${r.diff.toFixed(2)}, ${sqlEsc(r.status)}, ${r.cnpjValido}, ${r.chaveValida}, ${sqlEsc(r.divergencias.join(' | '))});`
      );
      if (limit && DATA.length > limit) ins.push(`-- ... (+${DATA.length - limit} INSERTs no download completo)`);
      return ddl.concat(ins).join('\\n');
    }
    function buildCsvString(rows) {
      const q = v => { const s = String(v ?? ''); return /[;"\\n\\r]/.test(s) ? '"' + s.replace(/"/g, '""') + '"' : s; };
      const lines = ['NF;Serie;Emissao;Fornecedor;CNPJ;Pedido;Itens;vProd (R$);ICMS (R$);IPI (R$);Frete (R$);Valor NF (R$);Diferenca (R$);Status;CNPJ Valido;Chave Valida;Divergencias'];
      rows.forEach(r => lines.push([
        r.numero, r.serie, r.emissao, r.fornecedor, r.cnpj, r.pedido, r.itens.length,
        r.vProd.toFixed(2).replace('.',','), r.vIcms.toFixed(2).replace('.',','),
        r.vIpi.toFixed(2).replace('.',','), r.vFrete.toFixed(2).replace('.',','),
        r.vNf.toFixed(2).replace('.',','), r.diff.toFixed(2).replace('.',','),
        r.status, r.cnpjValido ? 'Sim' : 'Nao', r.chaveValida ? 'Sim' : 'Nao',
        r.divergencias.join(' | ')
      ].map(q).join(';')));
      return '\\uFEFF' + lines.join('\\r\\n');
    }
    function downloadFile(name, content, type) {
      const blob = new Blob([content], { type });
      const a = document.createElement('a');
      a.href = URL.createObjectURL(blob);
      a.download = name;
      a.click();
      URL.revokeObjectURL(a.href);
    }
    function renderSqlPreview() {
      document.getElementById('sql-preview').textContent = buildSqlString(12);
    }

    document.getElementById('ov-csv').addEventListener('click', () => downloadFile('conciliacao-nfe.csv', buildCsvString(getOvRows()), 'text/csv;charset=utf-8'));
    document.getElementById('ov-sql').addEventListener('click', () => downloadFile('conciliacao.sql', buildSqlString(0), 'application/sql;charset=utf-8'));
    document.getElementById('sql-dl-csv').addEventListener('click', () => downloadFile('conciliacao-nfe.csv', buildCsvString(DATA), 'text/csv;charset=utf-8'));
    document.getElementById('sql-dl-sql').addEventListener('click', () => downloadFile('conciliacao.sql', buildSqlString(0), 'application/sql;charset=utf-8'));
    document.getElementById('sql-dl-json').addEventListener('click', () => downloadFile('conciliacao.json', JSON.stringify(DATA, null, 2), 'application/json;charset=utf-8'));
    document.getElementById('sql-copy').addEventListener('click', async () => {
      try {
        await navigator.clipboard.writeText(buildSqlString(0));
        document.getElementById('sql-copied').textContent = 'SQL copiado!';
        setTimeout(() => document.getElementById('sql-copied').textContent = '', 2000);
      } catch {
        document.getElementById('sql-copied').textContent = 'Use o botão Baixar SQL';
      }
    });

    /* ================= INIT ================= */
    renderOverview();
    renderNotas();
    runCnpjCheck();
    runKeyCheck();
    auditXmlSample();
    renderSqlPreview();
  </script>
</body>
</html>
""";
        return template
                .replace("__DATA_JSON__", dataJson)
                .replace("__TOTAL_NF__", String.valueOf(totalNfs));
    }

    private static String brlNum(BigDecimal v) {
        return v.toPlainString().replace('.', ',');
    }

    private static String csv(String s) {
        if (s == null) return "";
        if (s.contains(";") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    private static String sqlStr(String s) {
        return "'" + (s == null ? "" : s.replace("'", "''")) + "'";
    }

    private static String jsStr(String s) {
        if (s == null) return "\"\"";
        return "\"" + s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r") + "\"";
    }
}
