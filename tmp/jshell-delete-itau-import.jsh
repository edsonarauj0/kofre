var url = "jdbc:mysql://localhost:3306/kofre_dev?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
var user = "root";
var pass = "Maria@997982503#282504.";
var importId = "452a5206-2b16-46a9-b885-1e4fc7bf9548";
var contaId = "106fa082-6307-478a-8777-9d414f7d23c0";
var referencia = "2026-06";
var backupPath = java.nio.file.Paths.get("tmp", "backup-itau-import-2026-06.txt");
var sb = new StringBuilder();
var conn = java.sql.DriverManager.getConnection(url, user, pass);
conn.setAutoCommit(false);

var saldoAntesStmt = conn.prepareStatement("select saldo_atual from contas where id = ?");
saldoAntesStmt.setString(1, contaId);
var saldoAntesRs = saldoAntesStmt.executeQuery();
saldoAntesRs.next();
var saldoAntes = saldoAntesRs.getBigDecimal(1);
sb.append("saldo_antes=").append(saldoAntes).append("\n");

var importStmt = conn.prepareStatement("select id, referencia, nome_arquivo, vencimento, total_fatura, valor_importado_pdf, total_itens_importados, total_lancamentos_gerados, criado_em from importacoes_fatura_cartao where id = ?");
importStmt.setString(1, importId);
var importRs = importStmt.executeQuery();
while (importRs.next()) {
  sb.append("importacao=").append(importRs.getString("id")).append(" | ").append(importRs.getString("referencia")).append(" | ").append(importRs.getString("nome_arquivo")).append(" | ").append(importRs.getString("vencimento")).append(" | ").append(importRs.getBigDecimal("total_fatura")).append(" | ").append(importRs.getBigDecimal("valor_importado_pdf")).append(" | ").append(importRs.getInt("total_itens_importados")).append(" | ").append(importRs.getInt("total_lancamentos_gerados")).append(" | ").append(importRs.getString("criado_em")).append("\n");
}

var transQuery = conn.prepareStatement("select id, descricao, valor, data_lancamento, parcela_numero, parcela_total, grupo_parcelamento_id, criado_em from transacoes where conta_id = ? and excluido = false and observacao like ? order by criado_em asc, data_lancamento asc, descricao asc");
transQuery.setString(1, contaId);
transQuery.setString(2, "Importado da fatura " + referencia + "%");
var transRs = transQuery.executeQuery();
int totalTrans = 0;
while (transRs.next()) {
  totalTrans++;
  sb.append("transacao=").append(transRs.getString("id")).append(" | ").append(transRs.getString("descricao")).append(" | ").append(transRs.getBigDecimal("valor")).append(" | ").append(transRs.getString("data_lancamento")).append(" | ").append(String.valueOf(transRs.getObject("parcela_numero"))).append("/").append(String.valueOf(transRs.getObject("parcela_total"))).append(" | ").append(String.valueOf(transRs.getString("grupo_parcelamento_id"))).append(" | ").append(transRs.getString("criado_em")).append("\n");
}
sb.append("total_transacoes_ativas=").append(totalTrans).append("\n");

var itemCountStmt = conn.prepareStatement("select count(*) from importacoes_fatura_cartao_itens where importacao_id = ? and excluido = false");
itemCountStmt.setString(1, importId);
var itemCountRs = itemCountStmt.executeQuery();
itemCountRs.next();
var totalItens = itemCountRs.getInt(1);
sb.append("total_itens_historico_ativos=").append(totalItens).append("\n");

java.nio.file.Files.writeString(backupPath, sb.toString(), java.nio.charset.StandardCharsets.UTF_8);

var updTrans = conn.prepareStatement("update transacoes set excluido = true, atualizado_em = now() where conta_id = ? and excluido = false and observacao like ?");
updTrans.setString(1, contaId);
updTrans.setString(2, "Importado da fatura " + referencia + "%");
int transExcluidas = updTrans.executeUpdate();

var updItens = conn.prepareStatement("update importacoes_fatura_cartao_itens set excluido = true, atualizado_em = now() where importacao_id = ? and excluido = false");
updItens.setString(1, importId);
int itensExcluidos = updItens.executeUpdate();

var updImport = conn.prepareStatement("update importacoes_fatura_cartao set excluido = true, atualizado_em = now() where id = ? and excluido = false");
updImport.setString(1, importId);
int importacoesExcluidas = updImport.executeUpdate();

var recalc = conn.prepareStatement("update contas c set c.saldo_atual = coalesce((select sum(case when t.tipo = 'RECEITA' then t.valor else -t.valor end) from transacoes t where t.conta_id = c.id and t.excluido = false), 0), c.atualizado_em = now() where c.id = ?");
recalc.setString(1, contaId);
int contasAtualizadas = recalc.executeUpdate();

conn.commit();

var saldoDepoisStmt = conn.prepareStatement("select saldo_atual from contas where id = ?");
saldoDepoisStmt.setString(1, contaId);
var saldoDepoisRs = saldoDepoisStmt.executeQuery();
saldoDepoisRs.next();
var saldoDepois = saldoDepoisRs.getBigDecimal(1);

System.out.println("backup=" + backupPath.toAbsolutePath());
System.out.println("transacoes_excluidas=" + transExcluidas);
System.out.println("itens_historico_excluidos=" + itensExcluidos);
System.out.println("importacoes_excluidas=" + importacoesExcluidas);
System.out.println("contas_recalculadas=" + contasAtualizadas);
System.out.println("saldo_antes=" + saldoAntes);
System.out.println("saldo_depois=" + saldoDepois);

conn.close();
/exit
