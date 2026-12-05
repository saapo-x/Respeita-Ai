package com.example.model

enum class ReportCategory(val raw: String, val labelPt: String) {
    FISICO("fisico", "Físico"),
    VERBAL("verbal", "Verbal"),
    CYBERBULLYING("cyberbullying", "Cyberbullying"),
    EXCLUSAO("exclusao", "Exclusão Social"),
    AMEACA("ameaca", "Ameaça / Outro");

    companion object {
        fun fromRaw(raw: String): ReportCategory =
            entries.firstOrNull { it.raw == raw } ?: VERBAL
    }
}

enum class ReportSeverity(val raw: String, val labelPt: String) {
    BAIXA("baixa", "Baixa"),
    MEDIA("media", "Média"),
    URGENTE("urgente", "Urgente");

    companion object {
        fun fromRaw(raw: String): ReportSeverity =
            entries.firstOrNull { it.raw == raw } ?: MEDIA
    }
}

enum class ReportLocation(val raw: String, val labelPt: String) {
    SALA_DE_AULA("sala_de_aula", "Sala de aula"),
    PATIO("patio", "Pátio / Recreio"),
    REDES_SOCIAIS("redes_sociais", "Redes sociais"),
    TRANSPORTE("transporte", "Transporte escolar"),
    OUTRO("outro", "Outro local");

    companion object {
        fun fromRaw(raw: String): ReportLocation =
            entries.firstOrNull { it.raw == raw } ?: OUTRO
    }
}

enum class ReportStatus(val raw: String, val labelPt: String) {
    RECEBIDA("recebida", "Recebida"),
    EM_ANALISE("em_analise", "Em análise"),
    EM_ACOMPANHAMENTO("em_acompanhamento", "Em acompanhamento"),
    RESOLVIDA("resolvida", "Resolvida");

    companion object {
        fun fromRaw(raw: String): ReportStatus =
            entries.firstOrNull { it.raw == raw } ?: RECEBIDA
    }
}

enum class MessageSenderRole(val raw: String, val labelPt: String) {
    ALUNO("aluno", "Estudante (Anônimo)"),
    ESCOLA("escola", "Equipe Escolar");

    companion object {
        fun fromRaw(raw: String): MessageSenderRole =
            entries.firstOrNull { it.raw == raw } ?: ALUNO
    }
}
