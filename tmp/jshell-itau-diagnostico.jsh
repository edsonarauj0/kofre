var conn = java.sql.DriverManager.getConnection("jdbc:mysql://localhost:3306/kofre_dev?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC", "root", "Maria@997982503#282504.");
String sql = "select descricao, valor, data_lancamento, parcela_numero, parcela_total, grupo_parcelamento_id, observacao from transacoes where conta_id = '106fa082-6307-478a-8777-9d414f7d23c0' and excluido = false and parcelada = true order by grupo_parcelamento_id, data_lancamento, parcela_numero";
var rs = conn.createStatement().executeQuery(sql);
while (rs.next()) { System.out.println(String.join(" | ", rs.getString("descricao"), String.valueOf(rs.getBigDecimal("valor")), String.valueOf(rs.getDate("data_lancamento")), String.valueOf(rs.getObject("parcela_numero")), String.valueOf(rs.getObject("parcela_total")), String.valueOf(rs.getString("grupo_parcelamento_id")))); }
conn.close();
/exit
