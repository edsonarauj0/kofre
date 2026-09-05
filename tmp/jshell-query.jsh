var conn = java.sql.DriverManager.getConnection("jdbc:mysql://localhost:3306/kofre_dev?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC", "root", "Maria@997982503#282504.");
String sql = """
select t.perfil_financeiro_id, c.id as conta_id, c.nome as conta_nome, c.instituicao, count(*) as total, min(t.criado_em) as primeiro, max(t.criado_em) as ultimo
from transacoes t
join contas c on c.id = t.conta_id
where t.excluido = false
  and t.observacao like 'Importado da fatura 2026-06%'
group by t.perfil_financeiro_id, c.id, c.nome, c.instituicao
order by total desc
""";
var rs = conn.createStatement().executeQuery(sql);
while (rs.next()) { System.out.println(String.join(" | ", String.valueOf(rs.getString("perfil_financeiro_id")), rs.getString("conta_id"), rs.getString("conta_nome"), rs.getString("instituicao"), String.valueOf(rs.getInt("total")), rs.getString("primeiro"), rs.getString("ultimo"))); }
conn.close();
/exit
