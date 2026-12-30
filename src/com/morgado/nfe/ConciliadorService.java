package com.morgado.nfe;

import com.morgado.nfe.Models.ItemNfe;
import com.morgado.nfe.Models.NotaFiscal;
import com.morgado.nfe.Models.PedidoCompra;
import com.morgado.nfe.Models.ResultadoConciliacao;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

public final class ConciliadorService {
    private static final BigDecimal PRICE_TOLERANCE = new BigDecimal("0.02");
    private static final BigDecimal CENT_TOLERANCE = new BigDecimal("0.05");

    public Map<String, PedidoCompra> carregarPedidos(Path csvPath) throws IOException {
        Map<String, PedidoCompra> map = new HashMap<>();
        List<String> lines = Files.readAllLines(csvPath, StandardCharsets.UTF_8);
        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty()) continue;
            String[] cols = line.split(";", -1);
            if (cols.length < 8) continue;
            PedidoCompra po = new PedidoCompra(
                    cols[0].trim(),
                    CnpjValidator.digitsOnly(cols[1]),
                    cols[2].trim(),
                    cols[3].trim(),
                    cols[4].trim(),
                    new BigDecimal(cols[5].trim()),
                    new BigDecimal(cols[6].trim()),
                    new BigDecimal(cols[7].trim())
            );
            map.put(po.numeroPedido(), po);
        }
        return map;
    }

    public List<ResultadoConciliacao> conciliarPasta(Path xmlDir, Path pedidosCsv) throws Exception {
        Map<String, PedidoCompra> pedidos = carregarPedidos(pedidosCsv);
        List<Path> xmls;
        try (Stream<Path> s = Files.list(xmlDir)) {
            xmls = s.filter(p -> p.toString().toLowerCase().endsWith(".xml"))
                    .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                    .toList();
        }
        List<ResultadoConciliacao> resultados = new ArrayList<>();
        for (Path xml : xmls) {
            NotaFiscal nota = XmlNfeParser.parse(xml);
            resultados.add(conciliarNota(nota, pedidos));
        }
        return resultados;
    }

    public ResultadoConciliacao conciliarNota(NotaFiscal nota, Map<String, PedidoCompra> pedidos) {
        List<String> divergencias = new ArrayList<>();
        boolean cnpjValido = CnpjValidator.isValidCnpj(nota.cnpjEmitente());
        boolean chaveValida = CnpjValidator.isValidChaveAcesso(nota.chaveAcesso());

        if (!cnpjValido) {
            divergencias.add("CNPJ emitente inválido");
        }
        if (!chaveValida) {
            divergencias.add("Chave de acesso inválida");
        }

        BigDecimal somaItens = nota.itens().stream()
                .map(ItemNfe::valorTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (somaItens.subtract(nota.vProd()).abs().compareTo(CENT_TOLERANCE) > 0) {
            divergencias.add("Soma dos itens diverge de vProd");
        }

        BigDecimal nfEsperada = nota.vProd().add(nota.vFrete()).subtract(nota.vDesc());
        BigDecimal difValor = nota.vNf().subtract(nfEsperada);
        if (difValor.abs().compareTo(CENT_TOLERANCE) > 0) {
            divergencias.add("Total da NF diverge de vProd + frete - desc");
        }

        ItemNfe primeiro = nota.itens().isEmpty() ? null : nota.itens().get(0);
        PedidoCompra po = (primeiro == null || primeiro.numeroPedido().isBlank())
                ? null
                : pedidos.get(primeiro.numeroPedido());

        if (po == null) {
            divergencias.add("Pedido não localizado");
        } else if (primeiro != null) {
            if (!CnpjValidator.digitsOnly(nota.cnpjEmitente()).equals(po.cnpjFornecedor())) {
                divergencias.add("CNPJ diferente do pedido");
            }
            if (primeiro.quantidade().compareTo(po.quantidade()) != 0) {
                divergencias.add("Quantidade divergente");
                BigDecimal qDif = primeiro.quantidade().subtract(po.quantidade());
                difValor = difValor.add(qDif.multiply(po.valorUnitario()));
            }
            if (po.valorUnitario().compareTo(BigDecimal.ZERO) > 0) {
                BigDecimal priceDiff = primeiro.valorUnitario().subtract(po.valorUnitario());
                BigDecimal pct = priceDiff.abs().divide(po.valorUnitario(), 4, RoundingMode.HALF_UP);
                if (pct.compareTo(PRICE_TOLERANCE) > 0) {
                    divergencias.add("Preço unitário acima da tolerância (2%)");
                    difValor = difValor.add(priceDiff.multiply(primeiro.quantidade()));
                }
            }
            BigDecimal icmsEsperado = primeiro.valorTotal().multiply(po.aliquotaIcms())
                    .setScale(2, RoundingMode.HALF_UP);
            if (primeiro.valorIcms().subtract(icmsEsperado).abs().compareTo(new BigDecimal("1.00")) > 0) {
                divergencias.add("ICMS destacado divergente");
                difValor = difValor.add(primeiro.valorIcms().subtract(icmsEsperado));
            }
        }

        String status;
        if (divergencias.isEmpty()) {
            status = "Conferida";
        } else if (po == null && divergencias.size() == 1) {
            status = "Pendente";
        } else {
            status = "Divergente";
        }

        return new ResultadoConciliacao(
                nota,
                po,
                status,
                divergencias,
                difValor.setScale(2, RoundingMode.HALF_UP),
                cnpjValido,
                chaveValida
        );
    }
}
