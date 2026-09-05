var conn = java.sql.DriverManager.getConnection("jdbc:mysql://localhost:3306/kofre_dev?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC", "root", "Maria@997982503#282504.");
String sql = "select descricao, valor, data_lancamento, parcela_numero, parcela_total, grupo_parcelamento_id from transacoes where conta_id = '106fa082-6307-478a-8777-9d414f7d23c0' and excluido = false and parcelada = true and parcela_total > 1 order by grupo_parcelamento_id, data_lancamento, parcela_numero";
var rs = conn.createStatement().executeQuery(sql);
while (rs.next()) { System.out.println(rs.getString(1)+" | "+rs.getBigDecimal(2)+" | "+rs.getDate(3)+" | "+rs.getObject(4)+"/"+rs.getObject(5)+" | "+rs.getString(6)); }
conn.close();
/exit
