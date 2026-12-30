package com.morgado.nfe;

import com.morgado.nfe.Models.ItemConciliacao;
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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

public final class ConciliadorService {
    private static final BigDecimal PRICE_TOLERANCE = new BigDecimal("0.02");
    private static final BigDecimal CENT_TOLERANCE = new BigDecimal("0.05");
    private static final BigDecimal ICMS_TOLERANCE = new BigDecimal("1.00");

    public Map<String, List<PedidoCompra>> carregarPedidos(Path csvPath) throws IOException {
        Map<String, List<PedidoCompra>> map = new LinkedHashMap<>();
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
            map.computeIfAbsent(po.numeroPedido(), k -> new ArrayList<>()).add(po);
        }
        return map;
    }

    public List<ResultadoConciliacao> conciliarPasta(Path xmlDir, Path pedidosCsv) throws Exception {
        Map<String, List<PedidoCompra>> pedidos = carregarPedidos(pedidosCsv);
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

    public ResultadoConciliacao conciliarNota(NotaFiscal nota, Map<String, List<PedidoCompra>> pedidos) {
        Set<String> divergencias = new LinkedHashSet<>();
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

        BigDecimal somaIpi = nota.itens().stream()
                .map(ItemNfe::valorIpi)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (somaIpi.subtract(nota.vIpi()).abs().compareTo(CENT_TOLERANCE) > 0) {
            divergencias.add("Soma de IPI diverge de ICMSTot/vIPI");
        }

        BigDecimal nfEsperada = nota.vProd().add(nota.vIpi()).add(nota.vFrete()).subtract(nota.vDesc());
        BigDecimal difValor = nota.vNf().subtract(nfEsperada);
        if (difValor.abs().compareTo(CENT_TOLERANCE) > 0) {
            divergencias.add("Total da NF diverge de vProd + IPI + frete - desc");
        }

        String numeroPedido = nota.itens().stream()
                .map(ItemNfe::numeroPedido)
                .filter(p -> p != null && !p.isBlank())
                .findFirst()
                .orElse("");

        List<PedidoCompra> poItens = numeroPedido.isBlank()
                ? List.of()
                : pedidos.getOrDefault(numeroPedido, List.of());

        List<ItemConciliacao> itensConciliados = new ArrayList<>();
        if (poItens.isEmpty()) {
            divergencias.add("Pedido não localizado");
            for (ItemNfe it : nota.itens()) {
                itensConciliados.add(new ItemConciliacao(it, null, false, false, false, false));
            }
        } else {
            if (cnpjValido && !CnpjValidator.digitsOnly(nota.cnpjEmitente()).equals(poItens.get(0).cnpjFornecedor())) {
                divergencias.add("CNPJ diferente do pedido");
            }

            Map<String, PedidoCompra> poByCode = new HashMap<>();
            for (PedidoCompra p : poItens) {
                poByCode.put(p.codigoItem(), p);
            }

            for (ItemNfe it : nota.itens()) {
                PedidoCompra poItem = poByCode.get(it.codigo());
                boolean qtdDiv = false;
                boolean precoDiv = false;
                boolean icmsDiv = false;
                boolean itemMissing = false;

                if (poItem == null) {
                    itemMissing = true;
                    divergencias.add("Item fora do pedido");
                } else {
                    if (it.quantidade().compareTo(poItem.quantidade()) != 0) {
                        qtdDiv = true;
                        divergencias.add("Quantidade divergente");
                        BigDecimal qDif = it.quantidade().subtract(poItem.quantidade());
                        difValor = difValor.add(qDif.multiply(poItem.valorUnitario()));
                    }
                    if (poItem.valorUnitario().compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal priceDiff = it.valorUnitario().subtract(poItem.valorUnitario());
                        BigDecimal pct = priceDiff.abs().divide(poItem.valorUnitario(), 4, RoundingMode.HALF_UP);
                        if (pct.compareTo(PRICE_TOLERANCE) > 0) {
                            precoDiv = true;
                            divergencias.add("Preço unitário acima da tolerância (2%)");
                            difValor = difValor.add(priceDiff.multiply(it.quantidade()));
                        }
                    }
                    BigDecimal icmsEsperado = it.valorTotal().multiply(poItem.aliquotaIcms())
                            .setScale(2, RoundingMode.HALF_UP);
                    if (it.valorIcms().subtract(icmsEsperado).abs().compareTo(ICMS_TOLERANCE) > 0) {
                        icmsDiv = true;
                        divergencias.add("ICMS destacado divergente");
                        difValor = difValor.add(it.valorIcms().subtract(icmsEsperado));
                    }
                }
                itensConciliados.add(new ItemConciliacao(it, poItem, qtdDiv, precoDiv, icmsDiv, itemMissing));
            }
        }

        String status;
        if (divergencias.isEmpty()) {
            status = "Conferida";
        } else if (poItens.isEmpty() && divergencias.size() == 1) {
            status = "Pendente";
        } else {
            status = "Divergente";
        }

        return new ResultadoConciliacao(
                nota,
                numeroPedido,
                List.copyOf(poItens),
                List.copyOf(itensConciliados),
                status,
                List.copyOf(divergencias),
                difValor.setScale(2, RoundingMode.HALF_UP),
                cnpjValido,
                chaveValida
        );
    }
}
