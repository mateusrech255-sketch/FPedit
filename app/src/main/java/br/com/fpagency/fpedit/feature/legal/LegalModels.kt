package br.com.fpagency.fpedit.feature.legal

enum class LegalSection(
    val key: String,
    val tabLabel: String,
    val fullTitle: String,
    val badgeText: String
) {
    PRIVACY_POLICY(
        key = "privacy",
        tabLabel = "Privacidade",
        fullTitle = "Política de Privacidade",
        badgeText = "LGPD · Lei nº 13.709/2018"
    ),
    TERMS_OF_SERVICE(
        key = "terms",
        tabLabel = "Termos",
        fullTitle = "Termos de Serviço",
        badgeText = "Condições Gerais de Uso"
    ),
    LEGAL_NOTICE(
        key = "disclaimer",
        tabLabel = "Aviso Legal",
        fullTitle = "Aviso Legal",
        badgeText = "Isenções e Propriedade Intelectual"
    );

    companion object {
        fun fromKey(key: String?): LegalSection {
            return entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
                ?: PRIVACY_POLICY
        }
    }
}

data class LegalHighlight(
    val label: String,
    val value: String
)

data class LegalClause(
    val id: String,
    val number: String,
    val shortTopic: String,
    val title: String,
    val paragraphs: List<String>,
    val bullets: List<String> = emptyList()
)

data class LegalDocument(
    val section: LegalSection,
    val lastUpdated: String,
    val summary: String,
    val highlights: List<LegalHighlight>,
    val clauses: List<LegalClause>
)

object LegalContentRepository {

    const val OFFICIAL_SITE_URL = "https://fpagency.com.br"
    const val OFFICIAL_DOMAIN = "fpagency.com.br"
    const val CONTROLLER_NAME = "FP Agency — Plataforma & Estúdio Criativo FPedit"

    fun getDocument(section: LegalSection): LegalDocument {
        return when (section) {
            LegalSection.PRIVACY_POLICY -> privacyPolicyDocument
            LegalSection.TERMS_OF_SERVICE -> termsOfServiceDocument
            LegalSection.LEGAL_NOTICE -> legalNoticeDocument
        }
    }

    private val privacyPolicyDocument = LegalDocument(
        section = LegalSection.PRIVACY_POLICY,
        lastUpdated = "Atualizado em Dezembro de 2026 · Versão 1.0",
        summary = "Esta Política descreve de forma transparente como a FP Agency coleta, utiliza, armazena e protege seus dados pessoais no aplicativo FPedit, em conformidade com a Lei Geral de Proteção de Dados (Lei nº 13.709/2018 — LGPD) e o Marco Civil da Internet (Lei nº 12.965/2014).",
        highlights = listOf(
            LegalHighlight(label = "Edição", value = "100% Local"),
            LegalHighlight(label = "Legendas & IA", value = "100% Offline"),
            LegalHighlight(label = "Proteção", value = "Padrão LGPD")
        ),
        clauses = listOf(
            LegalClause(
                id = "privacy_01",
                number = "01",
                shortTopic = "Dados de Conta",
                title = "Identificação, Autenticação e Perfil",
                paragraphs = listOf(
                    "Para autenticar sua sessão e sincronizar seu acesso com o painel oficial da FP Agency (fpagency.com.br), o FPedit utiliza o Firebase Authentication e o login oficial com Conta Google (Credential Manager).",
                    "Durante a autenticação e o uso da conta conectada, tratamos exclusivamente os dados estritamente necessários para identificar seu perfil:"
                ),
                bullets = listOf(
                    "Nome de exibição, endereço de e-mail, identificador único de usuário (UID) e URL da foto de perfil vinculada à sua conta;",
                    "Dados institucionais de função ou perfil profissional (como status de recrutador ou membro) sincronizados com a API oficial em fpagency.com.br;",
                    "Preferências locais opcionais configuradas na aba \"Eu\", incluindo nome artístico, @handle, biografia e foto escolhida na galeria do dispositivo."
                )
            ),
            LegalClause(
                id = "privacy_02",
                number = "02",
                shortTopic = "Mídias e IA Local",
                title = "Processamento Local de Vídeos, Áudios e IA Offline",
                paragraphs = listOf(
                    "A privacidade das suas criações é prioridade arquitetural do FPedit. Seus projetos privados, cortes na linha do tempo, fotos, vídeos e faixas de áudio selecionados por meio do Seletor de Mídia do Android (Photo Picker) permanecem armazenados localmente no seu dispositivo.",
                    "As ferramentas criativas operam diretamente no hardware do seu aparelho, sem upload oculto de rascunhos:"
                ),
                bullets = listOf(
                    "Renderização e exportação de vídeo/áudio executadas localmente via AndroidX Media3 Transformer e shaders gráficos AGSL;",
                    "Transcrição e geração automática de legendas processadas offline no próprio aparelho por meio de motor neural offline no dispositivo;",
                    "Narração por voz (Text-to-Speech) sintetizada localmente pelo mecanismo nativo de voz do sistema Android."
                )
            ),
            LegalClause(
                id = "privacy_03",
                number = "03",
                shortTopic = "Templates e Nuvem",
                title = "Publicação Voluntária de Templates e Comunicados",
                paragraphs = listOf(
                    "Seus vídeos nunca são enviados para a nuvem sem ação explícita sua. Apenas quando você decide voluntariamente publicar um modelo na galeria de Templates do FPedit, o arquivo de vídeo exportado e seus metadados públicos (título, descrição, categoria, proporção, nome, avatar e UID do autor) são enviados ao Google Firebase Storage para exibição aos demais usuários.",
                    "O aplicativo também consulta periodicamente o canal de comunicados (Inbox FP Agency) para exibir avisos oficiais, mantendo em armazenamento local (DataStore) o registro de avisos já lidos."
                )
            ),
            LegalClause(
                id = "privacy_04",
                number = "04",
                shortTopic = "Permissões",
                title = "Permissões do Sistema Android Utilizadas",
                paragraphs = listOf(
                    "O FPedit adota o princípio da minimização de privilégios, solicitando apenas permissões indispensáveis para os recursos acionados pelo usuário:"
                ),
                bullets = listOf(
                    "Acesso à Internet (INTERNET): necessário para autenticação segura, recuperação de senha, recebimento de comunicados oficiais, catálogo de templates e abertura de links externos;",
                    "Gravação de Áudio (RECORD_AUDIO): solicitada exclusivamente quando você utiliza recursos de gravação de voz ou locução dentro do editor;",
                    "Seletor Seguro de Mídia (Android Photo Picker): permite escolher vídeos e imagens pontuais sem exigir acesso irrestrito a todos os arquivos do seu aparelho."
                )
            ),
            LegalClause(
                id = "privacy_05",
                number = "05",
                shortTopic = "Parceiros e Anúncios",
                title = "Serviços de Terceiros, Pagamentos InfinitePay e Links Publicitários",
                paragraphs = listOf(
                    "Para viabilizar a distribuição gratuita das ferramentas locais de edição, o aplicativo pode abrir periodicamente links patrocinados de parceiros publicitários (como rede Adsterra) por meio de abas seguras do navegador do sistema (Chrome Custom Tabs), respeitando intervalos de exibição registrados localmente. Usuários com plano pago ativo (Creator, Pro ou Studio) ficam livres desses links patrocinados durante a vigência da assinatura.",
                    "A contratação opcional de assinaturas ou pacotes de créditos de IA em nuvem é processada externamente pela InfinitePay em ambiente criptografado (Pix e Cartão de Crédito). O FPedit não coleta nem armazena números de cartão de crédito, mantendo apenas o identificador do pedido, status de pagamento e saldo de créditos vinculados ao seu UID.",
                    "Ao interagir com páginas externas abertas no navegador, aplicam-se as políticas de privacidade e de cookies dos respectivos sites de destino. Infraestruturas de autenticação e armazenamento em nuvem contam com a proteção padrão do Google Firebase."
                )
            ),
            LegalClause(
                id = "privacy_06",
                number = "06",
                shortTopic = "Segurança e LGPD",
                title = "Armazenamento, Exclusão e Direitos do Titular",
                paragraphs = listOf(
                    "Todas as comunicações de rede entre o FPedit, o Firebase e os servidores fpagency.com.br ocorrem sob criptografia TLS/HTTPS. Dados locais de projetos (Room Database), preferências (DataStore) e miniaturas temporárias podem ser gerenciados diretamente por você a qualquer momento.",
                    "Nos termos do art. 18 da LGPD, você possui pleno direito a:"
                ),
                bullets = listOf(
                    "Confirmar a existência de tratamento, acessar e corrigir seus dados cadastrais junto à conta FP Agency;",
                    "Limpar imediatamente arquivos temporários em \"Eu > Limpar Cache de Mídia\", restaurar padrões ou excluir projetos locais individualmente;",
                    "Encerrar sua sessão autenticada (\"Sair da conta\") ou solicitar a revogação e eliminação de dados pessoais pelos canais oficiais em fpagency.com.br."
                )
            )
        )
    )

    private val termsOfServiceDocument = LegalDocument(
        section = LegalSection.TERMS_OF_SERVICE,
        lastUpdated = "Vigente em Dezembro de 2026 · Versão 1.0",
        summary = "Estes Termos de Serviço regulam o acesso e a utilização do aplicativo FPedit, disponibilizado pela FP Agency. Ao autenticar-se ou utilizar as ferramentas de edição, transcrição, áudio e templates, você concorda integralmente com as condições abaixo.",
        highlights = listOf(
            LegalHighlight(label = "Licença", value = "Uso Pessoal"),
            LegalHighlight(label = "Seus Vídeos", value = "100% Seus"),
            LegalHighlight(label = "Jurisdição", value = "Lei Brasileira")
        ),
        clauses = listOf(
            LegalClause(
                id = "terms_01",
                number = "01",
                shortTopic = "Objeto e Aceite",
                title = "Aceitação dos Termos e Escopo do Serviço",
                paragraphs = listOf(
                    "O FPedit é uma suíte móvel de edição audiovisual, geração de legendas, conversão de áudio, ferramentas criativas assistidas por IA local e compartilhamento de templates integrada ao ecossistema da FP Agency.",
                    "O acesso às funcionalidades do aplicativo pressupõe a leitura, compreensão e aceitação destes Termos de Serviço, da Política de Privacidade e do Aviso Legal. Caso não concorde com qualquer disposição, você deve interromper a utilização do aplicativo."
                )
            ),
            LegalClause(
                id = "terms_02",
                number = "02",
                shortTopic = "Conta e Acesso",
                title = "Elegibilidade, Conta FP Agency e Segurança",
                paragraphs = listOf(
                    "Para acessar o ambiente completo do FPedit, é necessário autenticar-se com suas credenciais da plataforma FP Agency (e-mail e senha) ou Conta Google autorizada.",
                    "Você é integralmente responsável por manter o sigilo de suas credenciais de acesso, pela veracidade das informações associadas ao seu perfil e por todas as ações realizadas enquanto sua sessão estiver conectada no dispositivo."
                )
            ),
            LegalClause(
                id = "terms_03",
                number = "03",
                shortTopic = "Licença de Uso",
                title = "Licença de Software e Propriedade do Aplicativo",
                paragraphs = listOf(
                    "A FP Agency concede a você uma licença limitada, pessoal, não exclusiva, intransferível e revogável para instalar e utilizar o FPedit em dispositivos Android compatíveis.",
                    "Todos os direitos relativos à marca FPedit, identidade visual FP Agency, código-fonte, interfaces, shaders personalizados e arquitetura de software pertencem exclusivamente à FP Agency e seus licenciantes, sendo vedado:"
                ),
                bullets = listOf(
                    "Realizar engenharia reversa, descompilação, modificação não autorizada ou redistribuição comercial do APK/AAB do aplicativo;",
                    "Explorar falhas, automatizar requisições abusivas contra as APIs fpagency.com.br ou burlar mecanismos de autenticação e segurança;",
                    "Remover avisos de direitos autorais, marcas registradas ou identificações institucionais presentes no software."
                )
            ),
            LegalClause(
                id = "terms_04",
                number = "04",
                shortTopic = "Conteúdo e Templates",
                title = "Titularidade sobre Projetos e Publicação de Templates",
                paragraphs = listOf(
                    "Você conserva todos os direitos de propriedade intelectual sobre os vídeos, imagens, locuções e projetos originais criados e exportados localmente em seu dispositivo.",
                    "Ao utilizar o recurso opcional de publicação de Templates na galeria comunitária do FPedit, você declara deter todos os direitos sobre o material enviado e concede à FP Agency e aos demais usuários do aplicativo uma licença mundial, gratuita e não exclusiva para exibir, baixar e utilizar referido modelo como base de edição dentro do aplicativo."
                )
            ),
            LegalClause(
                id = "terms_05",
                number = "05",
                shortTopic = "Uso Aceitável",
                title = "Condutas Vedadas e Conformidade Legal",
                paragraphs = listOf(
                    "Você compromete-se a utilizar o FPedit de forma ética e lícita, sendo estritamente proibido empregar o aplicativo ou publicar templates contendo material que:"
                ),
                bullets = listOf(
                    "Viole direitos autorais, direitos conexos, marcas, segredos comerciais ou direitos de imagem, voz e privacidade de terceiros;",
                    "Promova fraude, falsidade ideológica, desinformação maliciosa (deepfakes enganosos), discurso de ódio, assédio, violência ou qualquer ilícito penal;",
                    "Atente contra a proteção integral de crianças e adolescentes (ECA — Lei nº 8.069/1990) ou infrinja as Políticas do Programa para Desenvolvedores do Google Play."
                )
            ),
            LegalClause(
                id = "terms_06",
                number = "06",
                shortTopic = "Planos e Créditos IA",
                title = "Assinaturas Opcionais, Créditos de IA e Pagamento via InfinitePay",
                paragraphs = listOf(
                    "Os recursos principais de edição local, AutoCut, legendas offline e roteiros IA permanecem disponíveis no plano Starter Gratuito. Planos pagos (Creator, Pro e Studio) e recargas avulsas de créditos destinam-se ao uso ampliado de geração de imagem/vídeo por IA em nuvem e à remoção de links patrocinados enquanto o plano estiver ativo.",
                    "Todos os pagamentos são realizados externamente via Checkout Integrado da InfinitePay (Pix ou Cartão de Crédito), sendo os créditos e o status do plano liberados automaticamente apenas após confirmação servidor-a-servidor."
                )
            ),
            LegalClause(
                id = "terms_07",
                number = "07",
                shortTopic = "Suspensão e Foro",
                title = "Modificações, Suspensão e Legislação Aplicável",
                paragraphs = listOf(
                    "A FP Agency poderá atualizar recursos, aprimorar ferramentas técnicas, remover templates que violem estes Termos ou suspender o acesso de contas envolvidas em uso fraudulento ou abusivo, sem prejuízo das medidas legais cabíveis.",
                    "Estes Termos são regidos pelas leis da República Federativa do Brasil, ficando assegurado o foro competente na forma da legislação brasileira aplicável para dirimir eventuais controvérsias."
                )
            )
        )
    )

    private val legalNoticeDocument = LegalDocument(
        section = LegalSection.LEGAL_NOTICE,
        lastUpdated = "Revisado em Dezembro de 2026 · Versão 1.0",
        summary = "Este Aviso Legal esclarece os limites de responsabilidade técnica da FP Agency quanto aos conteúdos produzidos pelos usuários, direitos autorais de terceiros, precisão de recursos automatizados e integrações externas presentes no FPedit.",
        highlights = listOf(
            LegalHighlight(label = "Natureza", value = "Uso Técnico"),
            LegalHighlight(label = "Conteúdo", value = "Autoria Sua"),
            LegalHighlight(label = "Arquivos", value = "Salve Backups")
        ),
        clauses = listOf(
            LegalClause(
                id = "notice_01",
                number = "01",
                shortTopic = "Responsabilidade Editorial",
                title = "Autonomia e Responsabilidade Exclusiva do Usuário",
                paragraphs = listOf(
                    "O FPedit funciona estritamente como instrumento tecnológico de edição, montagem e pós-produção audiovisual. A FP Agency não realiza controle editorial prévio sobre projetos criados e exportados localmente no dispositivo do usuário.",
                    "Toda publicação, transmissão ou compartilhamento de vídeos e áudios exportados em redes sociais, plataformas de vídeo, mensageiros ou campanhas comerciais ocorre por conta e risco exclusivos do usuário criador."
                )
            ),
            LegalClause(
                id = "notice_02",
                number = "02",
                shortTopic = "Direitos Autorais",
                title = "Trilhas Sonoras, Imagens, Voz e Obras de Terceiros",
                paragraphs = listOf(
                    "A disponibilização de ferramentas de corte, extração e conversão de áudio ou sobreposição visual no FPedit não transfere nem concede licença sobre músicas protegidas, trechos de obras audiovisuais, fontes, logotipos ou fotografias de terceiros.",
                    "Cabe exclusivamente ao usuário verificar o licenciamento de trilhas sonoras e obter autorização expressa de uso de imagem e voz de quaisquer pessoas retratadas antes de divulgar ou monetizar seus vídeos em plataformas externas."
                )
            ),
            LegalClause(
                id = "notice_03",
                number = "03",
                shortTopic = "Precisão de IA & TTS",
                title = "Limitações de Transcrição Offline e Ferramentas Automatizadas",
                paragraphs = listOf(
                    "Funcionalidades como geração automática de legendas (IA neural offline), AutoCut, detecção de ritmo, remoção de pausas e síntese de voz (TTS) constituem recursos auxiliares automatizados cujo resultado depende da clareza do áudio, ruído ambiente e capacidade do dispositivo.",
                    "A FP Agency não garante exatidão ortográfica absoluta nas transcrições automáticas, recomendando-se sempre a revisão humana integral das legendas e narrações antes da exportação definitiva."
                )
            ),
            LegalClause(
                id = "notice_04",
                number = "04",
                shortTopic = "Links e Terceiros",
                title = "Conteúdos Externos, Avisos e Publicidade de Terceiros",
                paragraphs = listOf(
                    "Comunicados recebidos na aba de Avisos ou abas externas abertas via Chrome Custom Tabs (incluindo links patrocinados de redes publicitárias parceiras) podem direcionar o usuário para domínios operados por terceiros independentes.",
                    "A FP Agency não endossa, garante nem assume responsabilidade por produtos, serviços, promessas comerciais, disponibilidade técnica ou práticas adotadas por sites e anunciantes externos."
                )
            ),
            LegalClause(
                id = "notice_05",
                number = "05",
                shortTopic = "Garantias e Backup",
                title = "Disponibilidade Técnica e Preservação de Arquivos",
                paragraphs = listOf(
                    "O aplicativo é fornecido \"no estado em que se encontra\" (as is), buscando a melhor compatibilidade possível com codificadores de hardware Android (MediaCodec / Media3).",
                    "Como os projetos e rascunhos ficam gravados no armazenamento interno do aplicativo no seu celular, a desinstalação do FPedit, a limpeza de dados nas configurações do Android ou falhas físicas do aparelho apagarão os rascunhos locais. Mantenha sempre cópias de segurança dos seus vídeos originais e arquivos exportados."
                )
            ),
            LegalClause(
                id = "notice_06",
                number = "06",
                shortTopic = "Canal Institucional",
                title = "Identificação Institucional e Contato Oficial",
                paragraphs = listOf(
                    "O aplicativo FPedit é desenvolvido e operado sob a titularidade institucional da FP Agency. Comunicações oficiais, suporte à conta de recrutador/criador, notificações de direitos autorais e solicitações relativas à proteção de dados devem ser encaminhadas exclusivamente por meio do portal oficial https://fpagency.com.br."
                )
            )
        )
    )
}
