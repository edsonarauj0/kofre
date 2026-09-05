var conn = java.sql.DriverManager.getConnection("jdbc:mysql://localhost:3306/kofre_dev?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC", "root", "Maria@997982503#282504.");
String sql = "select descricao, valor, data_lancamento, parcela_numero, parcela_total, observacao from transacoes where conta_id = '106fa082-6307-478a-8777-9d414f7d23c0' and excluido = false and observacao like 'Importado da fatura 2026-06%' order by data_lancamento, descricao, parcela_numero";
var rs = conn.createStatement().executeQuery(sql);
int n = 0;
while (rs.next()) { n++; System.out.println(String.join(" | ", rs.getString("descricao"), String.valueOf(rs.getBigDecimal("valor")), String.valueOf(rs.getDate("data_lancamento")), String.valueOf(rs.getObject("parcela_numero")), String.valueOf(rs.getObject("parcela_total")))); }
System.out.println("total=" + n);
conn.close();
/exit
