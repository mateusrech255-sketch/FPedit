package br.com.fpagency.fpedit.feature.subscription

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pix
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.fpagency.fpedit.data.subscription.BillingCycle
import br.com.fpagency.fpedit.data.subscription.BillingOrderDto
import br.com.fpagency.fpedit.data.subscription.CreditPackCatalogItem
import br.com.fpagency.fpedit.data.subscription.SubscriptionPlanCatalogItem
import br.com.fpagency.fpedit.data.subscription.formatBillingDateBr
import br.com.fpagency.fpedit.data.subscription.formatBrlCents
import br.com.fpagency.fpedit.data.subscription.formatPlanDisplayName
import br.com.fpagency.fpedit.feature.legal.LegalSection

internal val SubBg = Color(0xFF0A0B0E)
internal val SubCardBg = Color(0xFF131620)
internal val SubCardAltBg = Color(0xFF171B28)
internal val SubBorder = Color(0xFF232738)
internal val SubCyan = Color(0xFF00D8F5)
internal val SubCyanInk = Color(0xFF051319)
internal val SubViolet = Color(0xFF8B5CF6)
internal val SubGreen = Color(0xFF10B981)
internal val SubAmber = Color(0xFFFFB74D)
internal val SubError = Color(0xFFFF6B6B)
internal val SubMuted = Color(0xFF969EB2)

@Composable
fun SubscriptionTopBar(
    isLoading: Boolean,
    onBackClick: () -> Unit,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(SubBg)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(SubCardBg)
                    .border(0.8.dp, SubBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Voltar",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = "Planos & Créditos IA",
                    color = Color.White,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Checkout seguro · InfinitePay",
                    color = SubMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        IconButton(
            onClick = onRefreshClick,
            enabled = !isLoading,
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(SubCardBg)
                .border(0.8.dp, SubBorder, CircleShape)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = SubCyan,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Atualizar status da assinatura",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SubscriptionWalletHeroCard(
    currentPlan: String,
    creditsBalance: Int,
    monthlyQuota: Int,
    expiresAtMs: Long?,
    isAdmin: Boolean,
    hasActivePaidPlan: Boolean,
    modifier: Modifier = Modifier
) {
    val planName = formatPlanDisplayName(currentPlan)
    val expiryFormatted = formatBillingDateBr(expiresAtMs)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF0E2634),
                        Color(0xFF141827),
                        Color(0xFF1B142E)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        SubCyan.copy(alpha = 0.65f),
                        SubViolet.copy(alpha = 0.5f)
                    )
                ),
                shape = RoundedCornerShape(22.dp)
            )
            .padding(18.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (hasActivePaidPlan) SubCyan.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(
                        0.8.dp,
                        if (hasActivePaidPlan) SubCyan.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.18f)
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = if (hasActivePaidPlan) Icons.Rounded.WorkspacePremium else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (hasActivePaidPlan) SubCyan else Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = planName.uppercase(),
                            color = if (hasActivePaidPlan) SubCyan else Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp
                        )
                    }
                }

                if (hasActivePaidPlan) {
                    Surface(
                        shape = CircleShape,
                        color = SubGreen.copy(alpha = 0.14f),
                        border = BorderStroke(0.8.dp, SubGreen.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = "ZERO ANÚNCIOS",
                            color = SubGreen,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Saldo disponível para IA em nuvem",
                color = SubMuted,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(3.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = SubCyan,
                    modifier = Modifier
                        .size(28.dp)
                        .padding(bottom = 2.dp)
                )
                Text(
                    text = if (isAdmin) "Ilimitado" else "$creditsBalance",
                    color = Color.White,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
                if (!isAdmin) {
                    Text(
                        text = if (creditsBalance == 1) "crédito" else "créditos",
                        color = Color(0xFFD0D6E6),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            }

            if (monthlyQuota > 0 && !isAdmin) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Cota mensal do plano: $monthlyQuota créditos",
                    color = SubMuted,
                    fontSize = 11.sp,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }

            if (expiryFormatted != null && !isAdmin && hasActivePaidPlan) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Válido até $expiryFormatted",
                    color = SubCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HeroPaymentBadge(
                    icon = Icons.Rounded.Pix,
                    text = "Pix instantâneo",
                    tint = SubGreen
                )
                HeroPaymentBadge(
                    icon = Icons.Rounded.CreditCard,
                    text = "Cartão até 12x",
                    tint = SubCyan
                )
                HeroPaymentBadge(
                    icon = Icons.Rounded.Shield,
                    text = "InfinitePay",
                    tint = Color(0xFFD0D6E6)
                )
            }
        }
    }
}

@Composable
private fun HeroPaymentBadge(
    icon: ImageVector,
    text: String,
    tint: Color
) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.06f),
        border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.14f))
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = text,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun ServerConfigNoticeBanner(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        color = SubAmber.copy(alpha = 0.10f),
        border = BorderStroke(0.9.dp, SubAmber.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = SubAmber,
                modifier = Modifier
                    .size(18.dp)
                    .padding(top = 1.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "Checkout InfinitePay aguardando ativação",
                    color = SubAmber,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Configure INFINITEPAY_HANDLE e INFINITEPAY_API_KEY no Cloudflare Worker pelo terminal e faça o deploy para liberar os pagamentos reais.",
                    color = Color(0xFFE4E7F0),
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }
}

@Composable
fun PendingCheckoutBanner(
    orderNsu: String,
    hasCheckoutUrl: Boolean,
    isVerifying: Boolean,
    onVerifyClick: () -> Unit,
    onReopenClick: () -> Unit,
    onCancelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF1E1A12),
        border = BorderStroke(1.dp, SubAmber.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = SubAmber,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Checkout em andamento",
                    color = SubAmber,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = "Pedido $orderNsu · Assim que o pagamento for concluído na InfinitePay, confirmamos automaticamente.",
                color = Color(0xFFD5DAE8),
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onVerifyClick,
                    enabled = !isVerifying,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SubAmber,
                        contentColor = Color(0xFF1A1205)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                ) {
                    if (isVerifying) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color(0xFF1A1205),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = if (isVerifying) "Verificando..." else "Já paguei · Verificar",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (hasCheckoutUrl) {
                    OutlinedButton(
                        onClick = onReopenClick,
                        shape = CircleShape,
                        border = BorderStroke(0.9.dp, SubBorder),
                        modifier = Modifier.heightIn(min = 42.dp)
                    ) {
                        Text(
                            text = "Reabrir",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            TextButton(
                onClick = onCancelClick,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(
                    text = "Cancelar checkout pendente",
                    color = SubMuted,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
fun PaymentConfirmedBanner(
    message: String,
    receiptUrl: String?,
    onOpenReceipt: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        color = SubGreen.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, SubGreen.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = SubGreen,
                        modifier = Modifier
                            .size(20.dp)
                            .padding(top = 1.dp)
                    )
                    Text(
                        text = message,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 18.sp
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Fechar aviso",
                        tint = SubMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            if (!receiptUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { onOpenReceipt(receiptUrl) },
                    shape = CircleShape,
                    border = BorderStroke(0.9.dp, SubGreen.copy(alpha = 0.5f))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                        contentDescription = null,
                        tint = SubGreen,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Ver comprovante",
                        color = SubGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun ErrorInlineBanner(
    message: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(14.dp),
        color = SubError.copy(alpha = 0.12f),
        border = BorderStroke(0.9.dp, SubError.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = message,
                color = Color(0xFFFFB3B3),
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Fechar erro",
                    tint = SubError,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun BillingCycleSelector(
    selectedCycle: BillingCycle,
    annualDiscountPercent: Int,
    onSelectCycle: (BillingCycle) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(CircleShape)
            .background(SubCardBg)
            .border(0.8.dp, SubBorder, CircleShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BillingCycleOption(
            label = "Mensal",
            badgeText = null,
            selected = selectedCycle == BillingCycle.MONTHLY,
            onClick = { onSelectCycle(BillingCycle.MONTHLY) },
            modifier = Modifier.weight(1f)
        )
        BillingCycleOption(
            label = "Anual",
            badgeText = "-$annualDiscountPercent% OFF",
            selected = selectedCycle == BillingCycle.ANNUAL,
            onClick = { onSelectCycle(BillingCycle.ANNUAL) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun BillingCycleOption(
    label: String,
    badgeText: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) SubCyan else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (selected) SubCyanInk else Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1
        )
        if (!badgeText.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                shape = CircleShape,
                color = if (selected) SubCyanInk.copy(alpha = 0.16f) else SubCyan.copy(alpha = 0.15f)
            ) {
                Text(
                    text = badgeText,
                    color = if (selected) SubCyanInk else SubCyan,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun SubscriptionPlanCard(
    plan: SubscriptionPlanCatalogItem,
    selectedCycle: BillingCycle,
    isCurrentPlan: Boolean,
    isLoadingThisPlan: Boolean,
    checkoutBusy: Boolean,
    onSelectPlan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAnnual = selectedCycle == BillingCycle.ANNUAL
    val headlinePrice = if (isAnnual) {
        formatBrlCents(plan.annualMonthlyEquivalentCents)
    } else {
        formatBrlCents(plan.monthlyPriceCents)
    }
    val subPriceLabel = if (isAnnual) {
        "${formatBrlCents(plan.annualPriceCents)} cobrado por ano · ${plan.annualTotalCredits} créditos liberados"
    } else {
        "${plan.monthlyCredits} créditos IA liberados por 30 dias"
    }

    val cardBrush = if (plan.highlighted) {
        Brush.linearGradient(
            listOf(Color(0xFF102433), Color(0xFF151929), Color(0xFF1A142B))
        )
    } else {
        Brush.linearGradient(listOf(SubCardBg, SubCardBg))
    }

    val borderBrush = if (plan.highlighted) {
        Brush.linearGradient(
            listOf(SubCyan.copy(alpha = 0.85f), SubViolet.copy(alpha = 0.7f))
        )
    } else if (isCurrentPlan) {
        Brush.linearGradient(
            listOf(SubGreen.copy(alpha = 0.65f), SubGreen.copy(alpha = 0.35f))
        )
    } else {
        Brush.linearGradient(listOf(SubBorder, SubBorder))
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(cardBrush)
            .border(
                width = if (plan.highlighted || isCurrentPlan) 1.2.dp else 0.9.dp,
                brush = borderBrush,
                shape = RoundedCornerShape(20.dp)
            )
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = plan.name,
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isCurrentPlan) {
                    Surface(
                        shape = CircleShape,
                        color = SubGreen.copy(alpha = 0.16f),
                        border = BorderStroke(0.7.dp, SubGreen.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "PLANO ATUAL",
                            color = SubGreen,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                if (!plan.badge.isNullOrBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = if (plan.highlighted) SubCyan else SubViolet.copy(alpha = 0.18f),
                        border = if (plan.highlighted) null else BorderStroke(0.7.dp, SubViolet.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = plan.badge,
                            color = if (plan.highlighted) SubCyanInk else Color(0xFFD8C2FF),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = plan.tagline,
            color = SubMuted,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = headlinePrice,
                color = Color.White,
                fontSize = 27.sp,
                fontWeight = FontWeight.ExtraBold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Text(
                text = "/mês",
                color = SubMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(3.dp))

        Text(
            text = subPriceLabel,
            color = if (plan.highlighted) SubCyan else Color(0xFFC5CBE0),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            plan.features.forEach { feature ->
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (plan.highlighted) SubCyan else SubGreen,
                        modifier = Modifier
                            .size(16.dp)
                            .padding(top = 1.dp)
                    )
                    Text(
                        text = feature,
                        color = Color(0xFFE0E5F2),
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val ctaLabel = when {
            isLoadingThisPlan -> "Abrindo InfinitePay..."
            isCurrentPlan -> "Renovar ${plan.name}"
            else -> "Assinar ${plan.name}"
        }

        Button(
            onClick = onSelectPlan,
            enabled = !checkoutBusy,
            shape = CircleShape,
            colors = if (plan.highlighted) {
                ButtonDefaults.buttonColors(
                    containerColor = SubCyan,
                    contentColor = SubCyanInk
                )
            } else {
                ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF23283A),
                    contentColor = Color.White
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 46.dp)
        ) {
            if (isLoadingThisPlan) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = if (plan.highlighted) SubCyanInk else Color.White,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = ctaLabel,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
fun FreeStarterPlanCard(
    isCurrentPlan: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        color = SubCardBg,
        border = BorderStroke(0.9.dp, if (isCurrentPlan) SubCyan.copy(alpha = 0.45f) else SubBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Starter Gratuito",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (isCurrentPlan) {
                        Surface(
                            shape = CircleShape,
                            color = SubCyan.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "ATUAL",
                                color = SubCyan,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "Edição local, AutoCut, legendas offline e exportação continuam 100% liberados + 2 créditos iniciais de IA.",
                    color = SubMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "R$ 0",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
}

@Composable
fun CreditTopUpSection(
    creditPacks: List<CreditPackCatalogItem>,
    activeCheckoutItemId: String?,
    onBuyPack: (CreditPackCatalogItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Recargas Avulsas de Créditos IA",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Pagamento único via Pix ou Cartão · créditos acumulam e não expiram.",
                color = SubMuted,
                fontSize = 12.sp
            )
        }

        creditPacks.forEach { pack ->
            val isLoadingThis = activeCheckoutItemId == pack.id
            val checkoutBusy = activeCheckoutItemId != null
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (pack.highlighted) Color(0xFF13222B) else SubCardBg,
                border = BorderStroke(
                    width = if (pack.highlighted) 1.1.dp else 0.9.dp,
                    color = if (pack.highlighted) SubCyan.copy(alpha = 0.6f) else SubBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SubCyan.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = SubCyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = pack.name,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (!pack.badge.isNullOrBlank()) {
                                    Surface(
                                        shape = CircleShape,
                                        color = SubCyan.copy(alpha = 0.18f)
                                    ) {
                                        Text(
                                            text = pack.badge,
                                            color = SubCyan,
                                            fontSize = 8.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${formatBrlCents(pack.priceCents)} · ${formatBrlCents(pack.priceCents / pack.credits.coerceAtLeast(1))}/cr",
                                color = SubMuted,
                                fontSize = 11.sp,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = { onBuyPack(pack) },
                        enabled = !checkoutBusy,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (pack.highlighted) SubCyan else Color(0xFF23283A),
                            contentColor = if (pack.highlighted) SubCyanInk else Color.White
                        ),
                        modifier = Modifier.heightIn(min = 38.dp)
                    ) {
                        if (isLoadingThis) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                color = if (pack.highlighted) SubCyanInk else Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "Comprar",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AiCreditCostBreakdownCard(
    modifier: Modifier = Modifier
) {
    val rows = listOf(
        "Editor local, AutoCut e Legendas Offline" to "0 créditos",
        "Roteiros e Ganchos Virais (Gemini AI)" to "0 créditos",
        "Gerar / Estender Imagem 2K (Nano Banana)" to "2 créditos",
        "Gerar Vídeo IA 360p (rápido)" to "4–8 créditos",
        "Gerar Vídeo IA 720p HD (Omni)" to "12–24 créditos"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        color = SubCardBg,
        border = BorderStroke(0.9.dp, SubBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Transparência de consumo de créditos",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            rows.forEachIndexed { index, (label, cost) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        color = Color(0xFFD5DAE8),
                        fontSize = 12.sp,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp)
                    )
                    Text(
                        text = cost,
                        color = if (cost.startsWith("0")) SubGreen else SubCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
                if (index < rows.lastIndex) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                }
            }
        }
    }
}

@Composable
fun RecentBillingOrdersCard(
    orders: List<BillingOrderDto>,
    onOpenReceipt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        color = SubCardBg,
        border = BorderStroke(0.9.dp, SubBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Histórico recente de pedidos",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            orders.forEachIndexed { index, order ->
                val isPaid = order.status.equals("paid", ignoreCase = true)
                val isFailed = order.status.equals("failed", ignoreCase = true)
                val statusLabel = when {
                    isPaid -> "PAGO"
                    isFailed -> "FALHOU"
                    else -> "PENDENTE"
                }
                val statusColor = when {
                    isPaid -> SubGreen
                    isFailed -> SubError
                    else -> SubAmber
                }
                val dateLabel = formatBillingDateBr(order.paidAt ?: order.createdAt).orEmpty()
                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = formatPlanDisplayName(order.planId),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "$dateLabel · ${formatBrlCents(order.amountCents)}",
                                color = SubMuted,
                                fontSize = 11.sp,
                                style = TextStyle(fontFeatureSettings = "tnum")
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = statusColor.copy(alpha = 0.14f),
                            border = BorderStroke(0.6.dp, statusColor.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = statusLabel,
                                color = statusColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    val receipt = order.receiptUrl
                    if (!receipt.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenReceipt(receipt) }
                                .padding(vertical = 3.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = SubCyan,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Abrir comprovante InfinitePay",
                                color = SubCyan,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                if (index < orders.lastIndex) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                }
            }
        }
    }
}

@Composable
fun InfinitePaySecurityFooter(
    onOpenLegalSection: (LegalSection) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(18.dp),
        color = SubCardAltBg,
        border = BorderStroke(0.8.dp, SubBorder)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = SubCyan,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Pagamento protegido pela InfinitePay",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Seus dados de cartão nunca passam pelos servidores do FPedit. A confirmação acontece em ambiente criptografado da InfinitePay (Pix instantâneo ou cartão em até 12x) e os créditos são liberados automaticamente após validação servidor-a-servidor.",
                color = SubMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Termos de Serviço",
                    color = SubCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onOpenLegalSection(LegalSection.TERMS_OF_SERVICE) }
                        .padding(vertical = 4.dp)
                )
                Text(
                    text = "Política de Privacidade",
                    color = SubCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onOpenLegalSection(LegalSection.PRIVACY_POLICY) }
                        .padding(vertical = 4.dp)
                )
            }
        }
    }
}
