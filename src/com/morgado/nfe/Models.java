package com.morgado.nfe;

import java.math.BigDecimal;
import java.util.List;

public final class Models {
    private Models() {}

    public record ItemNfe(
            String codigo,
            String descricao,
            String ncm,
            String cfop,
            BigDecimal quantidade,
            BigDecimal valorUnitario,
            BigDecimal valorTotal,
            BigDecimal aliquotaIcms,
            BigDecimal valorIcms,
            String numeroPedido
    ) {}

    public record NotaFiscal(
            String arquivo,
            String chaveAcesso,
            String numero,
            String serie,
            String dataEmissao,
            String cnpjEmitente,
            String fornecedor,
            BigDecimal vProd,
            BigDecimal vFrete,
            BigDecimal vDesc,
            BigDecimal vIcms,
            BigDecimal vNf,
            List<ItemNfe> itens
    ) {}

    public record PedidoCompra(
            String numeroPedido,
            String cnpjFornecedor,
            String fornecedor,
            String codigoItem,
            String descricao,
            BigDecimal quantidade,
            BigDecimal valorUnitario,
            BigDecimal aliquotaIcms
    ) {}

    public record ResultadoConciliacao(
            NotaFiscal nota,
            PedidoCompra pedido,
            String status,
            List<String> divergencias,
            BigDecimal diferencaValor,
            boolean cnpjValido,
            boolean chaveValida
    ) {}
}
