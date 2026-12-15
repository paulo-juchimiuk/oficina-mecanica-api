DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'autenticacao') THEN
        CREATE ROLE autenticacao LOGIN PASSWORD '${senha_autenticacao}';
    END IF;
END
$$;

GRANT SELECT ON cliente TO autenticacao;
