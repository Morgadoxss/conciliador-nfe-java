package com.morgado.nfe;

import com.morgado.nfe.Models.NotaFiscal;
import com.morgado.nfe.Models.PedidoCompra;
import com.morgado.nfe.Models.ResultadoConciliacao;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public final class ConciliadorTest {
    private static int passed = 0;

    public static void main(String[] args) throws Exception {
        testCnpjValidation();
        testReconciliationRules();
        testExports();
        System.out.println("OK: " + passed + " testes passaram.");
    }

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FALHOU: " + msg);
        passed++;
    }

    private static void testCnpjValidation() {
        check(CnpjValidator.isValidCnpj("11222333000181"), "CNPJ valido sem mascara");
        check(CnpjValidator.isValidCnpj("11.222.333/0001-81"), "CNPJ valido com mascara");
        check(!CnpjValidator.isValidCnpj("11222333000180"), "CNPJ com DV invalido");
        check(!CnpjValidator.isValidCnpj("00000000000000"), "CNPJ repetido deve falhar");
        check(CnpjValidator.formatCnpj("11222333000181").equals("11.222.333/0001-81"), "Formatacao CNPJ");
    }

    private static void testReconciliationRules() throws Exception {
        ConciliadorService svc = new ConciliadorService();
        Path xmlDir = Path.of("data/xml");
        Path poCsv = Path.of("data/pedidos.csv");

        Map<String, PedidoCompra> pos = svc.carregarPedidos(poCsv);
        check(pos.size() == 11, "Deve carregar 11 pedidos");

        NotaFiscal n1 = XmlNfeParser.parse(xmlDir.resolve("nfe_001.xml"));
        check(CnpjValidator.isValidChaveAcesso(n1.chaveAcesso()), "Chave de acesso NF 1001 valida");
        ResultadoConciliacao r1 = svc.conciliarNota(n1, pos);
        check("Conferida".equals(r1.status()) && r1.divergencias().isEmpty(), "NF 1001 deve conferir");

        List<ResultadoConciliacao> all = svc.conciliarPasta(xmlDir, poCsv);
        check(all.size() == 12, "Deve conciliar 12 XMLs");

        ResultadoConciliacao r3 = byNum(all, "1003");
        check("Divergente".equals(r3.status()) && has(r3, "Preço"), "NF 1003 deve apontar preco");

        ResultadoConciliacao r5 = byNum(all, "1005");
        check("Divergente".equals(r5.status()) && has(r5, "Quantidade"), "NF 1005 deve apontar quantidade");

        ResultadoConciliacao r7 = byNum(all, "1007");
        check("Divergente".equals(r7.status()) && has(r7, "ICMS"), "NF 1007 deve apontar ICMS");

        ResultadoConciliacao r8 = byNum(all, "1008");
        check("Pendente".equals(r8.status()) && has(r8, "Pedido não localizado"), "NF 1008 sem pedido");

        ResultadoConciliacao r11 = byNum(all, "1011");
        check("Divergente".equals(r11.status()) && has(r11, "Total da NF"), "NF 1011 total divergente");

        ResultadoConciliacao r12 = byNum(all, "1012");
        check("Divergente".equals(r12.status()) && !r12.cnpjValido(), "NF 1012 CNPJ invalido");
    }

    private static void testExports() throws Exception {
        ConciliadorService svc = new ConciliadorService();
        List<ResultadoConciliacao> all = svc.conciliarPasta(Path.of("data/xml"), Path.of("data/pedidos.csv"));
        String csv = ReportExporter.buildCsv(all);
        check(csv.startsWith("\uFEFFNF;Serie;"), "CSV deve conter BOM UTF-8");
        String sql = ReportExporter.buildSql(all);
        check(sql.contains("CREATE TABLE IF NOT EXISTS nfe_conciliacao"), "SQL DDL gerado");
        String json = ReportExporter.buildJson(all);
        check(json.startsWith("[") && json.contains("\"1001\""), "JSON valido gerado");
    }

    private static ResultadoConciliacao byNum(List<ResultadoConciliacao> list, String num) {
        return list.stream().filter(r -> num.equals(r.nota().numero())).findFirst().orElseThrow();
    }

    private static boolean has(ResultadoConciliacao r, String term) {
        return r.divergencias().stream().anyMatch(d -> d.contains(term));
    }
}
