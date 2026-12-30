package com.morgado.nfe;

import com.morgado.nfe.Models.ItemNfe;
import com.morgado.nfe.Models.NotaFiscal;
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
        sb.append("NF;Serie;Emissao;Fornecedor;CNPJ;Pedido;Valor NF (R$);Diferenca (R$);Status;CNPJ Valido;Chave Valida;Divergencias\r\n");
        for (ResultadoConciliacao r : results) {
            NotaFiscal n = r.nota();
            String po = r.pedido() == null ? "" : r.pedido().numeroPedido();
            sb.append(csv(n.numero())).append(';')
              .append(csv(n.serie())).append(';')
              .append(csv(n.dataEmissao())).append(';')
              .append(csv(n.fornecedor())).append(';')
              .append(csv(CnpjValidator.formatCnpj(n.cnpjEmitente()))).append(';')
              .append(csv(po)).append(';')
              .append(csv(n.vNf().toPlainString().replace('.', ','))).append(';')
              .append(csv(r.diferencaValor().toPlainString().replace('.', ','))).append(';')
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
        sb.append("  valor_nf NUMERIC(14,2) NOT NULL,\n");
        sb.append("  diferenca_valor NUMERIC(14,2) NOT NULL,\n");
        sb.append("  status VARCHAR(20) NOT NULL,\n");
        sb.append("  cnpj_valido BOOLEAN NOT NULL,\n");
        sb.append("  chave_valida BOOLEAN NOT NULL,\n");
        sb.append("  divergencias TEXT\n");
        sb.append(");\n\n");
        for (ResultadoConciliacao r : results) {
            NotaFiscal n = r.nota();
            String po = r.pedido() == null ? "NULL" : sqlStr(r.pedido().numeroPedido());
            sb.append("INSERT INTO nfe_conciliacao VALUES (")
              .append(sqlStr(n.chaveAcesso())).append(", ")
              .append(sqlStr(n.numero())).append(", ")
              .append(sqlStr(n.dataEmissao())).append(", ")
              .append(sqlStr(n.fornecedor())).append(", ")
              .append(sqlStr(CnpjValidator.digitsOnly(n.cnpjEmitente()))).append(", ")
              .append(po).append(", ")
              .append(n.vNf().toPlainString()).append(", ")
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
            if (i > 0) sb.append(',');
            sb.append('{')
              .append("\"arquivo\":").append(jsStr(n.arquivo())).append(',')
              .append("\"numero\":").append(jsStr(n.numero())).append(',')
              .append("\"serie\":").append(jsStr(n.serie())).append(',')
              .append("\"emissao\":").append(jsStr(n.dataEmissao())).append(',')
              .append("\"chave\":").append(jsStr(n.chaveAcesso())).append(',')
              .append("\"fornecedor\":").append(jsStr(n.fornecedor())).append(',')
              .append("\"cnpj\":").append(jsStr(CnpjValidator.formatCnpj(n.cnpjEmitente()))).append(',')
              .append("\"pedido\":").append(jsStr(r.pedido() == null ? "" : r.pedido().numeroPedido())).append(',')
              .append("\"poQty\":").append(r.pedido() == null ? "null" : r.pedido().quantidade().toPlainString()).append(',')
              .append("\"poPrice\":").append(r.pedido() == null ? "null" : r.pedido().valorUnitario().toPlainString()).append(',')
              .append("\"poIcms\":").append(r.pedido() == null ? "null" : r.pedido().aliquotaIcms().multiply(BigDecimal.valueOf(100)).toPlainString()).append(',')
              .append("\"vProd\":").append(n.vProd().toPlainString()).append(',')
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
            for (int k = 0; k < n.itens().size(); k++) {
                ItemNfe it = n.itens().get(k);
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
                  .append("\"vIcms\":").append(it.valorIcms().toPlainString())
                  .append('}');
            }
            sb.append("]}");
        }
        sb.append(']');
        return sb.toString();
    }

    private static String buildHtml(List<ResultadoConciliacao> results) {
        String dataJson = buildJson(results).replace("</", "<\\/");
        return """
<!doctype html>
<html lang="pt-BR">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>Conciliador de NF-e & Pedidos — Java 21</title>
  <style>
    :root{--bg:#f4f5f7;--card:#ffffff;--ink:#1b2430;--muted:#5b6675;--line:#dde2e8;--accent:#c2410c;--accent-soft:#fff7ed;--ok:#15803d;--ok-bg:#dcfce7;--warn:#a16207;--warn-bg:#fef9c3;--bad:#b91c1c;--bad-bg:#fee2e2}
    *{box-sizing:border-box}
    body{margin:0;font-family:"Segoe UI",system-ui,-apple-system,Roboto,Arial,sans-serif;background:var(--bg);color:var(--ink);line-height:1.45}
    .wrap{max-width:1240px;margin:0 auto;padding:18px 18px 48px}
    nav{display:flex;flex-wrap:wrap;justify-content:space-between;align-items:center;gap:10px;padding-bottom:12px;border-bottom:1px solid var(--line);font-size:14px;margin-bottom:18px}
    nav a{color:var(--accent);text-decoration:none;font-weight:700}
    nav a:hover{text-decoration:underline}
    .ext{display:flex;gap:14px}
    .kicker{font-size:12px;font-weight:800;text-transform:uppercase;letter-spacing:.05em;color:var(--accent);margin:0 0 4px}
    h1{font-size:clamp(24px,4vw,36px);margin:0 0 6px;line-height:1.15}
    .sub{margin:0 0 14px;color:var(--muted);max-width:80ch}
    .badge-row{display:flex;flex-wrap:wrap;gap:8px;margin-bottom:16px}
    .chip{background:var(--card);border:1px solid var(--line);border-radius:999px;padding:4px 12px;font-size:12.5px;font-weight:700;color:var(--muted)}
    .filters{display:grid;grid-template-columns:repeat(3,1fr) auto;gap:10px;background:var(--card);border:1px solid var(--line);padding:12px;margin-bottom:12px;border-radius:8px}
    label{display:block;font-size:11.5px;font-weight:700;text-transform:uppercase;color:var(--muted);margin-bottom:4px}
    select,button{font:inherit;min-height:36px}
    select{width:100%;border:1px solid var(--line);border-radius:6px;padding:6px 8px;background:#fff;color:var(--ink)}
    .btn{border:1px solid var(--line);background:#fff;color:var(--ink);border-radius:6px;padding:0 14px;font-weight:700;font-size:13px;cursor:pointer;white-space:nowrap}
    .btn.primary{background:var(--accent);border-color:var(--accent);color:#fff}
    .btn:hover{filter:brightness(.96)}
    .kpis{display:grid;grid-template-columns:repeat(4,1fr);gap:10px;margin-bottom:12px}
    .kpi{background:var(--card);border:1px solid var(--line);border-left:4px solid var(--accent);border-radius:8px;padding:14px}
    .kpi.ok{border-left-color:var(--ok)}.kpi.bad{border-left-color:var(--bad)}.kpi.warn{border-left-color:var(--warn)}
    .kpi .l{font-size:12px;color:var(--muted);font-weight:600}
    .kpi .v{font-size:clamp(20px,2.8vw,30px);font-weight:800;margin:2px 0;white-space:nowrap}
    .kpi .s{font-size:12px;color:var(--muted)}
    .grid2{display:grid;grid-template-columns:1fr 1fr;gap:10px;margin-bottom:12px}
    .card{background:var(--card);border:1px solid var(--line);border-radius:8px;padding:14px;min-width:0}
    .card h2{font-size:15px;margin:0 0 10px}
    .bar-row{margin-bottom:9px}
    .bar-meta{display:flex;justify-content:space-between;font-size:13px;font-weight:600;margin-bottom:3px;gap:8px}
    .bar-track{height:10px;background:#edf0f4;border-radius:999px;overflow:hidden}
    .bar-fill{height:100%;background:var(--accent);border-radius:999px}
    .bar-fill.bad{background:var(--bad)}.bar-fill.ok{background:var(--ok)}
    .table-head{display:flex;flex-wrap:wrap;justify-content:space-between;align-items:center;gap:8px;margin-bottom:10px}
    .table-head h2{margin:0}
    table{width:100%;border-collapse:collapse;font-size:13.5px}
    th{text-align:left;font-size:11.5px;text-transform:uppercase;color:var(--muted);background:#f8fafc;padding:9px 8px;border-bottom:1px solid var(--line)}
    td{padding:9px 8px;border-bottom:1px solid var(--line);vertical-align:top}
    td.num,th.num{text-align:right;font-variant-numeric:tabular-nums;white-space:nowrap}
    tr.main{cursor:pointer}
    tr.main:hover{background:#fafbfc}
    tr.detail td{background:#f8fafc;font-size:12.5px}
    .pill{display:inline-block;padding:2px 9px;border-radius:999px;font-size:11.5px;font-weight:800;white-space:nowrap}
    .pill.Conferida{background:var(--ok-bg);color:var(--ok)}
    .pill.Divergente{background:var(--bad-bg);color:var(--bad)}
    .pill.Pendente{background:var(--warn-bg);color:var(--warn)}
    .detail-grid{display:grid;grid-template-columns:repeat(3,1fr);gap:10px}
    .code{font-family:ui-monospace,Consolas,monospace;font-size:12px;background:#eef2f6;padding:2px 6px;border-radius:4px;word-break:break-all}
    footer{margin-top:24px;padding-top:14px;border-top:1px solid var(--line);font-size:13px;color:var(--muted)}
    @media(max-width:900px){.kpis{grid-template-columns:1fr 1fr}.grid2{grid-template-columns:1fr}.filters{grid-template-columns:1fr 1fr}.detail-grid{grid-template-columns:1fr}}
    @media(max-width:560px){.filters{grid-template-columns:1fr}.kpis{grid-template-columns:1fr}.table-scroll{overflow-x:auto}}
  </style>
</head>
<body>
  <main class="wrap">
    <nav aria-label="Navegação">
      <a href="https://morgadoxss.github.io/portfolio/">← Voltar ao portfólio</a>
      <div class="ext">
        <a href="https://github.com/Morgadoxss/conciliador-nfe-java" target="_blank" rel="noreferrer">Código Java ↗</a>
        <a href="https://github.com/Morgadoxss" target="_blank" rel="noreferrer">GitHub ↗</a>
      </div>
    </nav>
    <p class="kicker">Java 21 · XML DOM · BigDecimal · Módulo 11 · SQL &amp; CSV</p>
    <h1>Conciliador de NF-e &amp; Pedidos</h1>
    <p class="sub">Relatório gerado pelo motor em <strong>Java 21</strong> (sem dependências externas): lê XMLs de NF-e, valida CNPJ e chave de acesso (módulo 11), confere soma de itens/frete/imposto e cruza cada nota com o pedido de compra. Clique em qualquer linha para abrir os itens do XML. Dados 100% fictícios.</p>
    <div class="badge-row">
      <span class="chip">Saída real: java com.morgado.nfe.Main</span>
      <span class="chip">Tolerância de preço: 2%</span>
      <span class="chip">Proteção XXE ativa</span>
      <span class="chip">Exporta CSV + SQL + JSON</span>
    </div>

    <div class="filters">
      <div>
        <label for="f-status">Status</label>
        <select id="f-status"><option value="all">Todos</option><option value="Conferida">Conferida</option><option value="Divergente">Divergente</option><option value="Pendente">Pendente</option></select>
      </div>
      <div>
        <label for="f-forn">Fornecedor</label>
        <select id="f-forn"><option value="all">Todos</option></select>
      </div>
      <div>
        <label for="f-div">Tipo de divergência</label>
        <select id="f-div"><option value="all">Todas</option></select>
      </div>
      <div style="display:flex;align-items:end;gap:8px">
        <button class="btn" id="btn-clear" type="button">Limpar</button>
        <button class="btn primary" id="btn-csv" type="button">Exportar CSV</button>
      </div>
    </div>

    <section class="kpis" aria-label="Indicadores">
      <div class="kpi"><div class="l">Notas auditadas</div><div class="v" id="k-total">0</div><div class="s" id="k-valor">R$ 0,00</div></div>
      <div class="kpi ok"><div class="l">Conferidas</div><div class="v" id="k-ok">0</div><div class="s" id="k-ok-pct">0%</div></div>
      <div class="kpi bad"><div class="l">Divergentes</div><div class="v" id="k-bad">0</div><div class="s" id="k-bad-val">R$ 0,00 em diferença</div></div>
      <div class="kpi warn"><div class="l">Pendentes (sem pedido)</div><div class="v" id="k-warn">0</div><div class="s">Aguardando vínculo</div></div>
    </section>

    <section class="grid2">
      <div class="card"><h2>Divergências detectadas pelo motor Java</h2><div id="chart-div"></div></div>
      <div class="card"><h2>Valor auditado por fornecedor</h2><div id="chart-forn"></div></div>
    </section>

    <section class="card">
      <div class="table-head"><h2>Resultado da conciliação XML × Pedido</h2><span id="row-count" class="chip">0 notas</span></div>
      <div class="table-scroll">
        <table>
          <thead>
            <tr><th>NF</th><th>Emissão</th><th>Fornecedor</th><th>Pedido</th><th class="num">Valor NF</th><th class="num">Diferença</th><th>Status</th><th>Auditoria</th></tr>
          </thead>
          <tbody id="tbody"></tbody>
        </table>
      </div>
    </section>

    <footer>Relatório estático gerado automaticamente por <strong>ConciliadorService.java</strong> (JDK 21) com dados fictícios de indústria vidreira / operações.</footer>
  </main>
  <script>
    const DATA = __DATA_JSON__;
    const fmtBRL = v => Number(v).toLocaleString('pt-BR',{style:'currency',currency:'BRL'});
    const esc = s => String(s ?? '').replace(/[&<>"']/g, m => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[m]));
    const fStatus = document.getElementById('f-status');
    const fForn = document.getElementById('f-forn');
    const fDiv = document.getElementById('f-div');
    let openSet = new Set();

    [...new Set(DATA.map(r => r.fornecedor))].sort().forEach(f => {
      const o = document.createElement('option'); o.value = f; o.textContent = f; fForn.appendChild(o);
    });
    [...new Set(DATA.flatMap(r => r.divergencias))].sort().forEach(d => {
      const o = document.createElement('option'); o.value = d; o.textContent = d; fDiv.appendChild(o);
    });

    function filtered(){
      return DATA.filter(r =>
        (fStatus.value === 'all' || r.status === fStatus.value) &&
        (fForn.value === 'all' || r.fornecedor === fForn.value) &&
        (fDiv.value === 'all' || r.divergencias.includes(fDiv.value))
      );
    }

    function renderBars(el, entries, cls, fmt){
      if(!entries.length){ el.innerHTML = '<p class="sub" style="margin:0">Nenhum registro no filtro.</p>'; return; }
      const max = Math.max(...entries.map(e => e[1]), 1);
      el.innerHTML = entries.map(([k,v]) =>
        `<div class="bar-row"><div class="bar-meta"><span>${esc(k)}</span><span>${fmt(v)}</span></div>` +
        `<div class="bar-track"><div class="bar-fill ${cls}" style="width:${(v/max*100).toFixed(1)}%"></div></div></div>`
      ).join('');
    }

    function render(){
      const rows = filtered();
      const totalVal = rows.reduce((a,r)=>a+Number(r.vNf),0);
      const ok = rows.filter(r=>r.status==='Conferida').length;
      const badRows = rows.filter(r=>r.status==='Divergente');
      const warn = rows.filter(r=>r.status==='Pendente').length;
      const absDiff = rows.reduce((a,r)=>a+Math.abs(Number(r.diff)),0);
      document.getElementById('k-total').textContent = rows.length;
      document.getElementById('k-valor').textContent = fmtBRL(totalVal);
      document.getElementById('k-ok').textContent = ok;
      document.getElementById('k-ok-pct').textContent = rows.length ? Math.round(ok/rows.length*100)+'% das notas' : '0%';
      document.getElementById('k-bad').textContent = badRows.length;
      document.getElementById('k-bad-val').textContent = fmtBRL(absDiff)+' em diferenças';
      document.getElementById('k-warn').textContent = warn;
      document.getElementById('row-count').textContent = rows.length + (rows.length===1?' nota':' notas');

      const divCount = {};
      rows.forEach(r => r.divergencias.forEach(d => divCount[d]=(divCount[d]||0)+1));
      renderBars(document.getElementById('chart-div'), Object.entries(divCount).sort((a,b)=>b[1]-a[1]), 'bad', v => v+(v===1?' nota':' notas'));

      const fornSum = {};
      rows.forEach(r => fornSum[r.fornecedor]=(fornSum[r.fornecedor]||0)+Number(r.vNf));
      renderBars(document.getElementById('chart-forn'), Object.entries(fornSum).sort((a,b)=>b[1]-a[1]), '', fmtBRL);

      const tb = document.getElementById('tbody');
      tb.innerHTML = rows.map(r => {
        const isOpen = openSet.has(r.arquivo);
        const it = r.itens[0] || {};
        const mainRow = `<tr class="main" data-id="${esc(r.arquivo)}">
          <td><strong>#${esc(r.numero)}</strong><br><span style="color:var(--muted);font-size:12px">Série ${esc(r.serie)}</span></td>
          <td>${esc(r.emissao)}</td>
          <td>${esc(r.fornecedor)}<br><span style="color:var(--muted);font-size:12px">${esc(r.cnpj)}</span></td>
          <td>${r.pedido ? esc(r.pedido) : '<span style="color:var(--muted)">—</span>'}</td>
          <td class="num">${fmtBRL(r.vNf)}</td>
          <td class="num" style="color:${Number(r.diff)!==0?'var(--bad)':'var(--muted)'}">${fmtBRL(r.diff)}</td>
          <td><span class="pill ${esc(r.status)}">${esc(r.status)}</span></td>
          <td>${r.divergencias.length ? esc(r.divergencias.join(' · ')) : 'Sem divergências'}</td>
        </tr>`;
        if(!isOpen) return mainRow;
        return mainRow + `<tr class="detail"><td colspan="8">
          <div class="detail-grid">
            <div><strong>Item do XML (${esc(r.arquivo)})</strong><br>${esc(it.codigo)} — ${esc(it.descricao)}<br>NCM ${esc(it.ncm)} · CFOP ${esc(it.cfop)}<br>Qtd: ${it.qtd} · Unit: ${fmtBRL(it.unit)} · ICMS: ${it.pIcms}% (${fmtBRL(it.vIcms)})</div>
            <div><strong>Pedido de Compra</strong><br>${r.pedido ? `${esc(r.pedido)} · Qtd: ${r.poQty} · Unit: ${fmtBRL(r.poPrice)} · ICMS: ${r.poIcms}%` : 'Sem pedido vinculado no CSV'}<br>Frete: ${fmtBRL(r.vFrete)} · Desc.: ${fmtBRL(r.vDesc)}</div>
            <div><strong>Validação fiscal</strong><br>CNPJ (Mód. 11): ${r.cnpjValido?'Válido':'INVÁLIDO'}<br>Chave 44 díg.: ${r.chaveValida?'Válida':'INVÁLIDA'}<br><span class="code">${esc(r.chave)}</span></div>
          </div>
        </td></tr>`;
      }).join('') || '<tr><td colspan="8" style="color:var(--muted);padding:16px">Nenhuma nota neste filtro.</td></tr>';

      tb.querySelectorAll('tr.main').forEach(tr => tr.addEventListener('click', () => {
        const id = tr.getAttribute('data-id');
        if(openSet.has(id)) openSet.delete(id); else openSet.add(id);
        render();
      }));
    }

    document.getElementById('btn-clear').addEventListener('click', () => { fStatus.value='all'; fForn.value='all'; fDiv.value='all'; render(); });
    document.getElementById('btn-csv').addEventListener('click', () => {
      const rows = filtered();
      const head = ['NF','Serie','Emissao','Fornecedor','CNPJ','Pedido','Valor NF','Diferenca','Status','Divergencias'];
      const escCsv = v => { const s = String(v ?? ''); return /[;"\\n\\r]/.test(s) ? '"'+s.replace(/"/g,'""')+'"' : s; };
      const lines = [head, ...rows.map(r => [r.numero,r.serie,r.emissao,r.fornecedor,r.cnpj,r.pedido,String(r.vNf).replace('.',','),String(r.diff).replace('.',','),r.status,r.divergencias.join(' | ')])];
      const blob = new Blob(['\\uFEFF'+lines.map(l=>l.map(escCsv).join(';')).join('\\r\\n')],{type:'text/csv;charset=utf-8'});
      const a = document.createElement('a'); a.href = URL.createObjectURL(blob); a.download = 'conciliacao-nfe.csv'; a.click();
    });
    [fStatus,fForn,fDiv].forEach(el => el.addEventListener('change', render));
    render();
  </script>
</body>
</html>
""".replace("__DATA_JSON__", dataJson);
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
                .replace("\r", "\\r")
                .replace("\t", "\\t") + "\"";
    }
}
