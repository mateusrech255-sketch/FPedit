const GEMINI_INTERACTIONS_URL =
  "https://generativelanguage.googleapis.com/v1beta/interactions";
const FIREBASE_AUTH_JWKS_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const FIREBASE_APP_CHECK_JWKS_URL =
  "https://firebaseappcheck.googleapis.com/v1/jwks";

const MAX_BODY_BYTES = 10 * 1024 * 1024; // 10 MB
const MAX_BASE64_IMAGE_CHARS = 8 * 1024 * 1024; // ~6 MB raw image
const MAX_MEDIA_PROMPT_CHARS = 4_000;
const MAX_TEXT_PROMPT_CHARS = 16_000;
const INTERACTION_ID_REGEX = /^[A-Za-z0-9_.:-]{1,256}$/;

const IMAGE_MODELS = new Set([
  "gemini-nano-banana-3",
  "gemini-nano-banana-2.1",
]);
const VIDEO_MODELS = new Set(["gemini-omni-1.2-flash"]);
const TEXT_MODELS = new Set(["gemini-4-hydrogen", "gemini-3.5-flash-lite"]);

const ALLOWED_IMAGE_MIME_TYPES = new Set([
  "image/png",
  "image/jpeg",
  "image/webp",
]);
const ALLOWED_IMAGE_ASPECT_RATIOS = new Set([
  "16:9",
  "9:16",
  "1:1",
  "4:3",
  "3:4",
]);
const ALLOWED_IMAGE_SIZES = new Set(["1K", "2K"]);

const ALLOWED_VIDEO_ASPECT_RATIOS = new Set(["16:9", "9:16"]);
const ALLOWED_VIDEO_RESOLUTIONS = new Set(["360p", "720p"]);
const ALLOWED_VIDEO_DURATIONS = new Set([
  "3s",
  "4s",
  "5s",
  "6s",
  "7s",
  "8s",
  "9s",
  "10s",
]);

const RATE_LIMIT_WINDOW_SEC = 600; // 10 minutos
const IP_MAX_REQUESTS_PER_WINDOW = 30;
const UID_MEDIA_MAX_REQUESTS_PER_WINDOW = 15;
const UID_TEXT_MAX_REQUESTS_PER_WINDOW = 30;
const UID_CHECKOUT_MAX_REQUESTS_PER_WINDOW = 12;
const MAX_WEBHOOK_BODY_BYTES = 64 * 1024;
const DAY_MS = 86_400_000;
const DEFAULT_INFINITEPAY_API_BASE = "https://api.checkout.infinitepay.io";
const LEGACY_INFINITEPAY_CHECKOUT_BASE =
  "https://api.infinitepay.io/invoices/public/checkout";

const PLAN_MONTHLY_CREDITS: Record<string, number> = {
  free: 0,
  creator: 50,
  pro: 120,
  studio: 260,
};

let billingSchemaReady = false;
let creativeAssetsReady = false;

interface WorkerEnv extends Env {
  GEMINI_API_KEY: string;
  INFINITEPAY_API_KEY?: string;
  INFINITEPAY_HANDLE?: string;
  INFINITEPAY_WEBHOOK_SECRET?: string;
  INFINITEPAY_API_BASE_URL?: string;
  PLAN_CREATOR_PRICE_CENTS?: string;
  PLAN_PRO_PRICE_CENTS?: string;
  PLAN_STUDIO_PRICE_CENTS?: string;
  ANNUAL_DISCOUNT_PERCENT?: string;
  CORS_ALLOWED_ORIGINS?: string;
  ASSETS_BUCKET?: R2Bucket;
}

type CreativeAssetType =
  | "text_style"
  | "sticker"
  | "effect"
  | "filter"
  | "transition";

const ALLOWED_ASSET_TYPES = new Set<CreativeAssetType>([
  "text_style",
  "sticker",
  "effect",
  "filter",
  "transition",
]);

interface CreativeAssetRow {
  id: string;
  type: CreativeAssetType;
  name: string;
  category: string;
  badge: string | null;
  accent_hex: string;
  preview_colors_json: string;
  preview_text: string | null;
  is_pro: number;
  version: number;
  size_bytes: number;
  sha256: string | null;
  bundle_json: string;
  r2_key: string | null;
  extra_r2_key: string | null;
  extra_file_name: string | null;
  extra_content_type: string | null;
  is_active: number;
  sort_order: number;
  updated_at: number;
}

interface CreativeAssetSeed {
  id: string;
  type: CreativeAssetType;
  name: string;
  category: string;
  badge: string | null;
  accentHex: string;
  previewColors: string[];
  previewText: string | null;
  isPro: boolean;
  version: number;
  sortOrder: number;
  bundle: Record<string, unknown>;
}

const CREATIVE_ASSETS_SEED_VERSION = 1798500000000;

const CREATIVE_ASSETS_SEED: CreativeAssetSeed[] = [
  // --- TEXT STYLES (6) ---
  {
    id: "cloud_text_neon_cyber",
    type: "text_style",
    name: "Neon Cyber",
    category: "viral",
    badge: "NOVO",
    accentHex: "#00D8F5",
    previewColors: ["#051622", "#00D8F5"],
    previewText: "NEON",
    isPro: false,
    version: 1,
    sortOrder: 10,
    bundle: {
      fontFamily: "bold",
      textColorHex: "#FFFFFF",
      backgroundColorHex: "#99051622",
      strokeColorHex: "#00D8F5",
      shadowColorHex: "#00D8F5",
      defaultFontSize: 28,
      animation: "zoom",
    },
  },
  {
    id: "cloud_text_tiktok_viral",
    type: "text_style",
    name: "TikTok Viral",
    category: "viral",
    badge: "VIRAL",
    accentHex: "#FFE600",
    previewColors: ["#111111", "#FFE600"],
    previewText: "VIRAL",
    isPro: false,
    version: 1,
    sortOrder: 20,
    bundle: {
      fontFamily: "bold",
      textColorHex: "#111111",
      backgroundColorHex: "#FFFFE600",
      strokeColorHex: null,
      shadowColorHex: "#66000000",
      defaultFontSize: 26,
      animation: "zoom",
    },
  },
  {
    id: "cloud_text_hacker_hud",
    type: "text_style",
    name: "Hacker HUD",
    category: "tech",
    badge: "TECH",
    accentHex: "#34D399",
    previewColors: ["#041A12", "#10B981"],
    previewText: "CODE",
    isPro: false,
    version: 1,
    sortOrder: 30,
    bundle: {
      fontFamily: "mono",
      textColorHex: "#34D399",
      backgroundColorHex: "#CC041A12",
      strokeColorHex: "#10B981",
      shadowColorHex: "#10B981",
      defaultFontSize: 23,
      animation: "fade",
    },
  },
  {
    id: "cloud_text_pink_pop",
    type: "text_style",
    name: "Pink Pop",
    category: "aesthetic",
    badge: "PRO",
    accentHex: "#EC4899",
    previewColors: ["#2B071E", "#EC4899"],
    previewText: "POP",
    isPro: true,
    version: 1,
    sortOrder: 40,
    bundle: {
      fontFamily: "bold",
      textColorHex: "#FFFFFF",
      backgroundColorHex: "#E6DB2777",
      strokeColorHex: "#FDE047",
      shadowColorHex: "#EC4899",
      defaultFontSize: 28,
      animation: "zoom",
    },
  },
  {
    id: "cloud_text_cinema_gold",
    type: "text_style",
    name: "Cinema Gold",
    category: "cinema",
    badge: "PRO",
    accentHex: "#F59E0B",
    previewColors: ["#1C1404", "#F59E0B"],
    previewText: "GOLD",
    isPro: true,
    version: 1,
    sortOrder: 50,
    bundle: {
      fontFamily: "serif",
      textColorHex: "#FDE68A",
      backgroundColorHex: null,
      strokeColorHex: "#92400E",
      shadowColorHex: "#F59E0B",
      defaultFontSize: 30,
      animation: "fade",
    },
  },
  {
    id: "cloud_text_royal_violet",
    type: "text_style",
    name: "Royal Violet",
    category: "aesthetic",
    badge: "PRO",
    accentHex: "#8B5CF6",
    previewColors: ["#190B2E", "#8B5CF6"],
    previewText: "GLOW",
    isPro: true,
    version: 1,
    sortOrder: 60,
    bundle: {
      fontFamily: "bold",
      textColorHex: "#F5F3FF",
      backgroundColorHex: "#B3190B2E",
      strokeColorHex: "#A855F7",
      shadowColorHex: "#8B5CF6",
      defaultFontSize: 27,
      animation: "slide",
    },
  },

  // --- STICKERS (6) ---
  {
    id: "cloud_sticker_live_rec",
    type: "sticker",
    name: "AO VIVO • REC",
    category: "social",
    badge: "NOVO",
    accentHex: "#EF4444",
    previewColors: ["#2B0B0E", "#EF4444"],
    previewText: "AO VIVO",
    isPro: false,
    version: 1,
    sortOrder: 10,
    bundle: {
      kind: "graphic",
      template: "live_badge",
      text: "AO VIVO",
      subText: "REC • HD",
      textColorHex: "#FFFFFF",
      bgColorHex: "#DC2626",
      accentColorHex: "#FF5252",
      positionX: 0.22,
      positionY: 0.14,
      scale: 0.34,
      durationUs: 3500000,
      animationIn: "fade_in",
    },
  },
  {
    id: "cloud_sticker_neon_subscribe",
    type: "sticker",
    name: "Inscreva-se",
    category: "social",
    badge: "CTA",
    accentHex: "#00D8F5",
    previewColors: ["#06202B", "#00D8F5"],
    previewText: "INSCREVA-SE",
    isPro: false,
    version: 1,
    sortOrder: 20,
    bundle: {
      kind: "graphic",
      template: "subscribe_pill",
      text: "INSCREVA-SE",
      subText: "ATIVE O SININHO",
      textColorHex: "#051319",
      bgColorHex: "#00D8F5",
      accentColorHex: "#6366F1",
      positionX: 0.5,
      positionY: 0.78,
      scale: 0.44,
      durationUs: 3000000,
      animationIn: "zoom_in",
    },
  },
  {
    id: "cloud_sticker_comic_boom",
    type: "sticker",
    name: "BOOM!",
    category: "viral",
    badge: "POP",
    accentHex: "#FFE600",
    previewColors: ["#2E1A04", "#F59E0B"],
    previewText: "BOOM!",
    isPro: false,
    version: 1,
    sortOrder: 30,
    bundle: {
      kind: "graphic",
      template: "starburst",
      text: "BOOM!",
      subText: null,
      textColorHex: "#111111",
      bgColorHex: "#FFE600",
      accentColorHex: "#FF5252",
      positionX: 0.5,
      positionY: 0.28,
      scale: 0.36,
      durationUs: 2400000,
      animationIn: "shake_in",
    },
  },
  {
    id: "cloud_sticker_verified_pro",
    type: "sticker",
    name: "Verificado PRO",
    category: "badges",
    badge: "PRO",
    accentHex: "#38BDF8",
    previewColors: ["#072033", "#0EA5E9"],
    previewText: "VERIFICADO",
    isPro: true,
    version: 1,
    sortOrder: 40,
    bundle: {
      kind: "graphic",
      template: "verified_seal",
      text: "VERIFICADO",
      subText: "PRO",
      textColorHex: "#FFFFFF",
      bgColorHex: "#0284C7",
      accentColorHex: "#00D8F5",
      positionX: 0.78,
      positionY: 0.16,
      scale: 0.28,
      durationUs: 3500000,
      animationIn: "zoom_in",
    },
  },
  {
    id: "cloud_sticker_neon_arrow",
    type: "sticker",
    name: "Olha Isso",
    category: "viral",
    badge: "PRO",
    accentHex: "#22D3EE",
    previewColors: ["#071A26", "#8B5CF6"],
    previewText: "OLHA",
    isPro: true,
    version: 1,
    sortOrder: 50,
    bundle: {
      kind: "graphic",
      template: "neon_arrow",
      text: "OLHA ISSO",
      subText: null,
      textColorHex: "#FFFFFF",
      bgColorHex: "#00D8F5",
      accentColorHex: "#8B5CF6",
      positionX: 0.5,
      positionY: 0.34,
      scale: 0.36,
      durationUs: 2800000,
      animationIn: "slide_right",
    },
  },
  {
    id: "cloud_sticker_breaking_banner",
    type: "sticker",
    name: "Urgente",
    category: "news",
    badge: "PRO",
    accentHex: "#F43F5E",
    previewColors: ["#2A0710", "#E11D48"],
    previewText: "URGENTE",
    isPro: true,
    version: 1,
    sortOrder: 60,
    bundle: {
      kind: "graphic",
      template: "breaking_banner",
      text: "URGENTE",
      subText: "FPEDIT NEWS",
      textColorHex: "#FFFFFF",
      bgColorHex: "#E11D48",
      accentColorHex: "#FFE600",
      positionX: 0.5,
      positionY: 0.80,
      scale: 0.58,
      durationUs: 3500000,
      animationIn: "slide_up",
    },
  },

  // --- EFFECTS (5) ---
  {
    id: "cloud_fx_bass_drop",
    type: "effect",
    name: "Bass Drop",
    category: "beat",
    badge: "BEAT",
    accentHex: "#00D8F5",
    previewColors: ["#06202B", "#00D8F5"],
    previewText: "BASS",
    isPro: false,
    version: 1,
    sortOrder: 10,
    bundle: {
      shakeStrength: 0.85,
      shakeFreq: 31.0,
      zoomStrength: 0.16,
      zoomFreq: 3.2,
      strobeStrength: 0.18,
      strobeFreq: 2.0,
      glitchStrength: 0.0,
      vhsStrength: 0.0,
      dreamyStrength: 0.0,
      noirStrength: 0.0,
      neonStrength: 0.25,
    },
  },
  {
    id: "cloud_fx_rgb_prism",
    type: "effect",
    name: "Prisma RGB",
    category: "glitch",
    badge: "VIRAL",
    accentHex: "#F43F5E",
    previewColors: ["#07202D", "#EC4899"],
    previewText: "RGB",
    isPro: false,
    version: 1,
    sortOrder: 20,
    bundle: {
      shakeStrength: 0.25,
      shakeFreq: 42.0,
      zoomStrength: 0.05,
      zoomFreq: 2.0,
      strobeStrength: 0.0,
      strobeFreq: 0.0,
      glitchStrength: 0.92,
      vhsStrength: 0.0,
      dreamyStrength: 0.0,
      noirStrength: 0.0,
      neonStrength: 0.45,
    },
  },
  {
    id: "cloud_fx_paparazzi",
    type: "effect",
    name: "Paparazzi",
    category: "flash",
    badge: "HYPE",
    accentHex: "#F8FAFC",
    previewColors: ["#1F2430", "#FFFFFF"],
    previewText: "FLASH",
    isPro: false,
    version: 1,
    sortOrder: 30,
    bundle: {
      shakeStrength: 0.2,
      shakeFreq: 18.0,
      zoomStrength: 0.06,
      zoomFreq: 6.0,
      strobeStrength: 0.72,
      strobeFreq: 5.5,
      glitchStrength: 0.0,
      vhsStrength: 0.0,
      dreamyStrength: 0.25,
      noirStrength: 0.0,
      neonStrength: 0.0,
    },
  },
  {
    id: "cloud_fx_retro_cam",
    type: "effect",
    name: "Retro Cam",
    category: "vintage",
    badge: "PRO",
    accentHex: "#F59E0B",
    previewColors: ["#291B07", "#F59E0B"],
    previewText: "VHS",
    isPro: true,
    version: 1,
    sortOrder: 40,
    bundle: {
      shakeStrength: 0.15,
      shakeFreq: 7.5,
      zoomStrength: 0.02,
      zoomFreq: 1.5,
      strobeStrength: 0.0,
      strobeFreq: 0.0,
      glitchStrength: 0.35,
      vhsStrength: 0.95,
      dreamyStrength: 0.4,
      noirStrength: 0.0,
      neonStrength: 0.0,
    },
  },
  {
    id: "cloud_fx_cyber_storm",
    type: "effect",
    name: "Cyber Storm",
    category: "neon",
    badge: "PRO",
    accentHex: "#A855F7",
    previewColors: ["#1A0A2E", "#00D8F5"],
    previewText: "CYBER",
    isPro: true,
    version: 1,
    sortOrder: 50,
    bundle: {
      shakeStrength: 0.45,
      shakeFreq: 26.0,
      zoomStrength: 0.12,
      zoomFreq: 2.8,
      strobeStrength: 0.22,
      strobeFreq: 3.5,
      glitchStrength: 0.65,
      vhsStrength: 0.25,
      dreamyStrength: 0.0,
      noirStrength: 0.0,
      neonStrength: 1.0,
    },
  },

  // --- FILTERS (5) ---
  {
    id: "cloud_filter_teal_orange",
    type: "filter",
    name: "Teal & Orange",
    category: "cinema",
    badge: "HIT",
    accentHex: "#00D8F5",
    previewColors: ["#0F4C5C", "#F97316"],
    previewText: "T&O",
    isPro: false,
    version: 1,
    sortOrder: 10,
    bundle: {
      matrixRowMajor4x5: [
        1.16, 0.06, -0.10, 0.0, 10.0,
        -0.02, 1.02, 0.04, 0.0, 2.0,
        -0.12, 0.08, 1.18, 0.0, -4.0,
        0.0, 0.0, 0.0, 1.0, 0.0,
      ],
    },
  },
  {
    id: "cloud_filter_kodak_gold",
    type: "filter",
    name: "Kodak Gold",
    category: "vintage",
    badge: "FILM",
    accentHex: "#FBBF24",
    previewColors: ["#78350F", "#FCD34D"],
    previewText: "200",
    isPro: false,
    version: 1,
    sortOrder: 20,
    bundle: {
      matrixRowMajor4x5: [
        1.18, 0.08, 0.0, 0.0, 12.0,
        0.04, 1.06, 0.02, 0.0, 6.0,
        -0.04, 0.04, 0.84, 0.0, -4.0,
        0.0, 0.0, 0.0, 1.0, 0.0,
      ],
    },
  },
  {
    id: "cloud_filter_moody_matte",
    type: "filter",
    name: "Moody Matte",
    category: "cinema",
    badge: "DARK",
    accentHex: "#94A3B8",
    previewColors: ["#1E293B", "#475569"],
    previewText: "MATT",
    isPro: false,
    version: 1,
    sortOrder: 30,
    bundle: {
      matrixRowMajor4x5: [
        0.88, 0.06, 0.04, 0.0, 14.0,
        0.04, 0.90, 0.04, 0.0, 14.0,
        0.04, 0.06, 0.92, 0.0, 16.0,
        0.0, 0.0, 0.0, 1.0, 0.0,
      ],
    },
  },
  {
    id: "cloud_filter_cyber_tokyo",
    type: "filter",
    name: "Cyber Tokyo",
    category: "neon",
    badge: "PRO",
    accentHex: "#EC4899",
    previewColors: ["#0891B2", "#DB2777"],
    previewText: "TYO",
    isPro: true,
    version: 1,
    sortOrder: 40,
    bundle: {
      matrixRowMajor4x5: [
        1.18, -0.06, 0.14, 0.0, 6.0,
        -0.08, 0.94, 0.12, 0.0, -2.0,
        0.10, 0.12, 1.28, 0.0, 12.0,
        0.0, 0.0, 0.0, 1.0, 0.0,
      ],
    },
  },
  {
    id: "cloud_filter_clean_influencer",
    type: "filter",
    name: "Clean Glow",
    category: "portrait",
    badge: "PRO",
    accentHex: "#38BDF8",
    previewColors: ["#FDE68A", "#38BDF8"],
    previewText: "GLOW",
    isPro: true,
    version: 1,
    sortOrder: 50,
    bundle: {
      matrixRowMajor4x5: [
        1.08, 0.02, 0.02, 0.0, 10.0,
        0.02, 1.08, 0.02, 0.0, 10.0,
        0.02, 0.02, 1.10, 0.0, 12.0,
        0.0, 0.0, 0.0, 1.0, 0.0,
      ],
    },
  },

  // --- TRANSITIONS (4) ---
  {
    id: "cloud_trans_zoom_punch",
    type: "transition",
    name: "Zoom Punch",
    category: "dinâmico",
    badge: "VIRAL",
    accentHex: "#00D8F5",
    previewColors: ["#051D29", "#00D8F5"],
    previewText: "ZOOM",
    isPro: false,
    version: 1,
    sortOrder: 10,
    bundle: {
      kind: "zoom_punch",
      defaultDurationUs: 450000,
      startScale: 1.55,
      endScale: 1.0,
      offsetXStart: 0.0,
      offsetYStart: 0.0,
      rotationStartDeg: 0.0,
      overlayColorHex: "#FFFFFF",
      overlayPeakAlpha: 0.25,
    },
  },
  {
    id: "cloud_trans_whip_right",
    type: "transition",
    name: "Whip Pan",
    category: "dinâmico",
    badge: "FAST",
    accentHex: "#38BDF8",
    previewColors: ["#0B1F3A", "#38BDF8"],
    previewText: "WHIP",
    isPro: false,
    version: 1,
    sortOrder: 20,
    bundle: {
      kind: "whip_pan",
      defaultDurationUs: 400000,
      startScale: 1.18,
      endScale: 1.0,
      offsetXStart: -0.75,
      offsetYStart: 0.0,
      rotationStartDeg: -4.0,
      overlayColorHex: "#00D8F5",
      overlayPeakAlpha: 0.16,
    },
  },
  {
    id: "cloud_trans_light_leak",
    type: "transition",
    name: "Light Leak",
    category: "cinema",
    badge: "PRO",
    accentHex: "#FB923C",
    previewColors: ["#7C2D12", "#FDBA74"],
    previewText: "LEAK",
    isPro: true,
    version: 1,
    sortOrder: 30,
    bundle: {
      kind: "light_leak",
      defaultDurationUs: 700000,
      startScale: 1.05,
      endScale: 1.0,
      offsetXStart: 0.0,
      offsetYStart: 0.0,
      rotationStartDeg: 0.0,
      overlayColorHex: "#FF9F43",
      overlayPeakAlpha: 0.78,
    },
  },
  {
    id: "cloud_trans_spin_whirl",
    type: "transition",
    name: "Spin Whirl",
    category: "dinâmico",
    badge: "PRO",
    accentHex: "#A855F7",
    previewColors: ["#1E1035", "#A855F7"],
    previewText: "SPIN",
    isPro: true,
    version: 1,
    sortOrder: 40,
    bundle: {
      kind: "spin_whirl",
      defaultDurationUs: 550000,
      startScale: 0.62,
      endScale: 1.0,
      offsetXStart: 0.0,
      offsetYStart: 0.0,
      rotationStartDeg: -28.0,
      overlayColorHex: "#8B5CF6",
      overlayPeakAlpha: 0.28,
    },
  },
];

interface BillingPlanCatalogItem {
  id: "creator" | "pro" | "studio";
  name: string;
  tagline: string;
  monthlyCredits: number;
  monthlyPriceCents: number;
  annualPriceCents: number;
  annualMonthlyEquivalentCents: number;
  annualTotalCredits: number;
  badge?: string;
  highlighted: boolean;
  features: string[];
}

interface CreditPackCatalogItem {
  id: "pack_30" | "pack_80" | "pack_200";
  name: string;
  credits: number;
  priceCents: number;
  badge?: string;
  highlighted: boolean;
}

interface UserSubscriptionRow {
  uid: string;
  plan_id: string;
  billing_cycle: string;
  status: string;
  started_at: number;
  expires_at: number;
  last_order_nsu: string | null;
  updated_at: number;
}

interface BillingOrderRow {
  order_nsu: string;
  uid: string;
  email: string | null;
  plan_id: string;
  billing_cycle: string;
  amount_cents: number;
  credits_to_grant: number;
  duration_days: number;
  status: string;
  checkout_url: string | null;
  invoice_slug: string | null;
  transaction_nsu: string | null;
  capture_method: string | null;
  paid_amount_cents: number | null;
  receipt_url: string | null;
  created_at: number;
  paid_at: number | null;
  updated_at: number;
}

interface ReconciledAccountState {
  uid: string;
  plan: string;
  creditsBalance: number;
  monthlyQuota: number;
  isAdmin: boolean;
  billingCycle: string;
  subscriptionStatus: string;
  expiresAt: number | null;
}

interface InfinitePayPaymentMeta {
  invoiceSlug?: string | null;
  transactionNsu?: string | null;
  captureMethod?: string | null;
  paidAmountCents?: number | null;
  receiptUrl?: string | null;
}

interface InfinitePayCheckResult {
  ok: boolean;
  paid: boolean;
  amount: number | null;
  paidAmount: number | null;
  installments: number | null;
  captureMethod: string | null;
  receiptUrl: string | null;
  error?: string;
}

interface JwtHeader {
  alg?: string;
  kid?: string;
  typ?: string;
}

interface FirebaseJwtPayload {
  aud?: string | string[];
  iss?: string;
  sub?: string;
  exp?: number;
  iat?: number;
  email?: string;
  email_verified?: boolean;
}

interface JwkKey extends JsonWebKey {
  kid?: string;
}

interface JwksResponse {
  keys?: JwkKey[];
}

interface SanitizedInputPart {
  type: "text" | "image";
  text?: string;
  mime_type?: string;
  data?: string;
}

interface SanitizedResponseFormat {
  type: "image" | "video";
  mime_type?: string;
  aspect_ratio?: string;
  image_size?: string;
  resolution?: string;
  duration?: string;
}

interface SanitizedInteractionRequest {
  model: string;
  input: SanitizedInputPart[];
  previous_interaction_id?: string;
  response_modalities?: string[];
  response_format?: SanitizedResponseFormat;
}

interface ValidatedPayloadResult {
  sanitized: SanitizedInteractionRequest;
  category: "image" | "video" | "text";
  creditCost: number;
}

interface ValidationError {
  status: number;
  message: string;
}

interface UserCreditRow {
  uid: string;
  plan: string;
  credits_balance: number;
}

function jsonResponse(
  body: Record<string, unknown>,
  status: number,
  extraHeaders?: Record<string, string>
): Response {
  const headers: Record<string, string> = {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
    "X-Content-Type-Options": "nosniff",
    ...extraHeaders,
  };
  return new Response(JSON.stringify(body), { status, headers });
}

function base64UrlToUint8Array(input: string): Uint8Array {
  const padded =
    input.replace(/-/g, "+").replace(/_/g, "/") +
    "=".repeat((4 - (input.length % 4)) % 4);
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) {
    bytes[i] = binary.charCodeAt(i);
  }
  return bytes;
}

async function fetchJwks(jwksUrl: string): Promise<JwkKey[]> {
  const cache = caches.default;
  const cacheKey = new Request(jwksUrl);
  const cached = await cache.match(cacheKey);
  if (cached) {
    const data = (await cached.json()) as JwksResponse;
    if (Array.isArray(data.keys) && data.keys.length > 0) {
      return data.keys;
    }
  }

  const response = await fetch(jwksUrl);
  if (!response.ok) {
    throw new Error(`Failed to fetch JWKS: ${response.status}`);
  }

  const clone = response.clone();
  const data = (await response.json()) as JwksResponse;
  const keys = Array.isArray(data.keys) ? data.keys : [];

  if (keys.length > 0) {
    const headers = new Headers(clone.headers);
    if (!headers.has("Cache-Control")) {
      headers.set("Cache-Control", "public, max-age=3600");
    }
    await cache.put(
      cacheKey,
      new Response(clone.body, { status: clone.status, headers })
    );
  }

  return keys;
}

async function verifyRs256Jwt(
  token: string,
  jwksUrl: string
): Promise<FirebaseJwtPayload> {
  const parts = token.split(".");
  if (parts.length !== 3) {
    throw new Error("Invalid JWT format");
  }

  const [headerB64, payloadB64, signatureB64] = parts;
  const decoder = new TextDecoder();
  const header = JSON.parse(
    decoder.decode(base64UrlToUint8Array(headerB64))
  ) as JwtHeader;
  const payload = JSON.parse(
    decoder.decode(base64UrlToUint8Array(payloadB64))
  ) as FirebaseJwtPayload;

  if (header.alg !== "RS256" || !header.kid) {
    throw new Error("Unsupported JWT algorithm or missing kid");
  }

  const now = Math.floor(Date.now() / 1000);
  if (typeof payload.exp !== "number" || payload.exp <= now) {
    throw new Error("Token expired");
  }
  if (typeof payload.iat !== "number" || payload.iat > now + 300) {
    throw new Error("Invalid token issue time");
  }

  const keys = await fetchJwks(jwksUrl);
  const jwk = keys.find((k) => k.kid === header.kid);
  if (!jwk) {
    throw new Error("Matching signing key not found");
  }

  const cryptoKey = await crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  );

  const signedData = new TextEncoder().encode(`${headerB64}.${payloadB64}`);
  const signatureBytes = base64UrlToUint8Array(signatureB64);
  const valid = await crypto.subtle.verify(
    "RSASSA-PKCS1-v1_5",
    cryptoKey,
    signatureBytes,
    signedData
  );

  if (!valid) {
    throw new Error("Invalid token signature");
  }

  return payload;
}

async function verifyFirebaseIdToken(
  token: string,
  projectId: string
): Promise<FirebaseJwtPayload> {
  const payload = await verifyRs256Jwt(token, FIREBASE_AUTH_JWKS_URL);
  if (payload.aud !== projectId) {
    throw new Error("Invalid token audience");
  }
  if (payload.iss !== `https://securetoken.google.com/${projectId}`) {
    throw new Error("Invalid token issuer");
  }
  if (!payload.sub || payload.sub.trim().length === 0) {
    throw new Error("Missing token subject");
  }
  return payload;
}

async function verifyFirebaseAppCheckToken(
  token: string,
  projectNumber: string,
  expectedAppId: string
): Promise<FirebaseJwtPayload> {
  const payload = await verifyRs256Jwt(token, FIREBASE_APP_CHECK_JWKS_URL);
  const expectedProjectAud = `projects/${projectNumber}`;
  const audValid = Array.isArray(payload.aud)
    ? payload.aud.includes(expectedProjectAud)
    : payload.aud === expectedProjectAud;

  if (!audValid) {
    throw new Error("Invalid App Check audience");
  }
  if (payload.iss !== `https://firebaseappcheck.googleapis.com/${projectNumber}`) {
    throw new Error("Invalid App Check issuer");
  }
  if (expectedAppId && payload.sub !== expectedAppId) {
    throw new Error("Invalid App Check app ID");
  }
  return payload;
}

function isAdminUser(payload: FirebaseJwtPayload, env: WorkerEnv): boolean {
  if (!payload.email || payload.email_verified !== true) return false;
  const admins = (env.ADMIN_EMAILS ?? "")
    .split(",")
    .map((e) => e.trim().toLowerCase())
    .filter(Boolean);
  return admins.includes(payload.email.toLowerCase());
}

async function readBoundedText(
  request: Request,
  maxBytes: number
): Promise<{ text?: string; tooLarge?: boolean }> {
  const contentLengthHeader = request.headers.get("Content-Length");
  if (contentLengthHeader) {
    const declared = Number(contentLengthHeader);
    if (Number.isFinite(declared) && declared > maxBytes) {
      return { tooLarge: true };
    }
  }

  const reader = request.body?.getReader();
  if (!reader) {
    return { text: "" };
  }

  const chunks: Uint8Array[] = [];
  let totalBytes = 0;

  while (true) {
    const { done, value } = await reader.read();
    if (done) break;
    totalBytes += value.byteLength;
    if (totalBytes > maxBytes) {
      await reader.cancel();
      return { tooLarge: true };
    }
    chunks.push(value);
  }

  const merged = new Uint8Array(totalBytes);
  let offset = 0;
  for (const chunk of chunks) {
    merged.set(chunk, offset);
    offset += chunk.byteLength;
  }
  return { text: new TextDecoder().decode(merged) };
}

function validateAndSanitizeRequest(
  raw: unknown
): { ok: true; value: ValidatedPayloadResult } | { ok: false; error: ValidationError } {
  if (!raw || typeof raw !== "object" || Array.isArray(raw)) {
    return { ok: false, error: { status: 400, message: "Invalid JSON object" } };
  }

  const body = raw as Record<string, unknown>;
  const model = body.model;
  if (typeof model !== "string") {
    return { ok: false, error: { status: 400, message: "Missing model" } };
  }

  const category: "image" | "video" | "text" | null = IMAGE_MODELS.has(model)
    ? "image"
    : VIDEO_MODELS.has(model)
      ? "video"
      : TEXT_MODELS.has(model)
        ? "text"
        : null;

  if (!category) {
    return { ok: false, error: { status: 403, message: "Model not allowed" } };
  }

  // Bloqueia campos perigosos/caros (ex.: tools com Google Search pago)
  if (body.tools !== undefined || body.generation_config !== undefined) {
    return {
      ok: false,
      error: {
        status: 403,
        message: "Parâmetros avançados não permitidos pelo cliente.",
      },
    };
  }

  let previousInteractionId: string | undefined;
  if (body.previous_interaction_id !== undefined && body.previous_interaction_id !== null) {
    if (
      category === "text" ||
      typeof body.previous_interaction_id !== "string" ||
      !INTERACTION_ID_REGEX.test(body.previous_interaction_id)
    ) {
      return {
        ok: false,
        error: { status: 400, message: "Invalid previous_interaction_id" },
      };
    }
    previousInteractionId = body.previous_interaction_id;
  }

  // Validar array input
  if (!Array.isArray(body.input) || body.input.length === 0 || body.input.length > 2) {
    return {
      ok: false,
      error: { status: 400, message: "Input deve ser um array com 1 ou 2 blocos." },
    };
  }

  const sanitizedInputs: SanitizedInputPart[] = [];
  let imageCount = 0;
  let textCount = 0;
  const maxTextChars =
    category === "text" ? MAX_TEXT_PROMPT_CHARS : MAX_MEDIA_PROMPT_CHARS;

  for (const item of body.input) {
    if (!item || typeof item !== "object" || Array.isArray(item)) {
      return { ok: false, error: { status: 400, message: "Invalid input part" } };
    }
    const part = item as Record<string, unknown>;
    if (part.type === "text") {
      if (typeof part.text !== "string" || part.text.trim().length === 0) {
        return { ok: false, error: { status: 400, message: "Prompt de texto vazio" } };
      }
      if (part.text.length > maxTextChars) {
        return {
          ok: false,
          error: {
            status: 400,
            message: `Prompt excede o limite de ${maxTextChars} caracteres.`,
          },
        };
      }
      textCount++;
      sanitizedInputs.push({ type: "text", text: part.text });
    } else if (part.type === "image") {
      if (category === "text") {
        return {
          ok: false,
          error: { status: 403, message: "Imagens não são permitidas neste modelo." },
        };
      }
      imageCount++;
      if (imageCount > 1) {
        return {
          ok: false,
          error: { status: 400, message: "Máximo de 1 imagem base por requisição." },
        };
      }
      if (
        typeof part.mime_type !== "string" ||
        !ALLOWED_IMAGE_MIME_TYPES.has(part.mime_type.toLowerCase())
      ) {
        return { ok: false, error: { status: 400, message: "MIME type de imagem não suportado." } };
      }
      if (
        typeof part.data !== "string" ||
        part.data.length === 0 ||
        part.data.length > MAX_BASE64_IMAGE_CHARS
      ) {
        return {
          ok: false,
          error: { status: 413, message: "Imagem base excede o tamanho máximo permitido." },
        };
      }
      sanitizedInputs.push({
        type: "image",
        mime_type: part.mime_type.toLowerCase(),
        data: part.data,
      });
    } else {
      return {
        ok: false,
        error: { status: 403, message: "Tipo de conteúdo de entrada não permitido." },
      };
    }
  }

  if (textCount === 0) {
    return {
      ok: false,
      error: { status: 400, message: "É necessário informar um prompt de texto." },
    };
  }

  // Reconstrução estrita do payload por categoria
  if (category === "text") {
    return {
      ok: true,
      value: {
        sanitized: {
          model,
          input: sanitizedInputs,
        },
        category: "text",
        creditCost: 0,
      },
    };
  }

  const rawFormat =
    body.response_format && typeof body.response_format === "object" && !Array.isArray(body.response_format)
      ? (body.response_format as Record<string, unknown>)
      : {};

  if (category === "image") {
    const aspectRatio =
      typeof rawFormat.aspect_ratio === "string" ? rawFormat.aspect_ratio : "16:9";
    if (!ALLOWED_IMAGE_ASPECT_RATIOS.has(aspectRatio)) {
      return { ok: false, error: { status: 400, message: "Formato de imagem inválido." } };
    }

    const imageSize =
      typeof rawFormat.image_size === "string" ? rawFormat.image_size : "2K";
    if (!ALLOWED_IMAGE_SIZES.has(imageSize)) {
      return {
        ok: false,
        error: {
          status: 403,
          message: "Resolução de imagem não permitida (apenas 1K ou 2K).",
        },
      };
    }

    const mimeType =
      typeof rawFormat.mime_type === "string"
        ? rawFormat.mime_type.toLowerCase()
        : "image/png";
    if (!ALLOWED_IMAGE_MIME_TYPES.has(mimeType)) {
      return { ok: false, error: { status: 400, message: "MIME de saída inválido." } };
    }

    const sanitized: SanitizedInteractionRequest = {
      model,
      input: sanitizedInputs,
      response_modalities: ["image"],
      response_format: {
        type: "image",
        mime_type: mimeType,
        aspect_ratio: aspectRatio,
        image_size: imageSize,
      },
    };
    if (previousInteractionId) {
      sanitized.previous_interaction_id = previousInteractionId;
    }

    return {
      ok: true,
      value: {
        sanitized,
        category: "image",
        creditCost: 2,
      },
    };
  }

  // category === "video"
  const videoFormat: SanitizedResponseFormat = { type: "video" };

  if (rawFormat.aspect_ratio !== undefined && rawFormat.aspect_ratio !== null) {
    if (
      typeof rawFormat.aspect_ratio !== "string" ||
      !ALLOWED_VIDEO_ASPECT_RATIOS.has(rawFormat.aspect_ratio)
    ) {
      return {
        ok: false,
        error: { status: 400, message: "Formato de vídeo inválido (use 16:9 ou 9:16)." },
      };
    }
    videoFormat.aspect_ratio = rawFormat.aspect_ratio;
  } else if (!previousInteractionId) {
    videoFormat.aspect_ratio = "16:9";
  }

  const resolution =
    typeof rawFormat.resolution === "string"
      ? rawFormat.resolution.toLowerCase()
      : "720p";
  if (!ALLOWED_VIDEO_RESOLUTIONS.has(resolution)) {
    return {
      ok: false,
      error: {
        status: 403,
        message: "Resolução de vídeo não permitida (apenas 360p ou 720p).",
      },
    };
  }
  if (rawFormat.resolution !== undefined && rawFormat.resolution !== null) {
    videoFormat.resolution = resolution;
  }

  let durationSec = 10;
  if (rawFormat.duration !== undefined && rawFormat.duration !== null) {
    if (
      typeof rawFormat.duration !== "string" ||
      !ALLOWED_VIDEO_DURATIONS.has(rawFormat.duration.toLowerCase())
    ) {
      return {
        ok: false,
        error: {
          status: 403,
          message: "Duração de vídeo não permitida (máximo 10s por geração).",
        },
      };
    }
    videoFormat.duration = rawFormat.duration.toLowerCase();
    durationSec = Number(videoFormat.duration.replace("s", "")) || 10;
  }

  const creditCost =
    resolution === "360p"
      ? durationSec <= 5
        ? 4
        : 8
      : durationSec <= 5
        ? 12
        : 24;

  const sanitized: SanitizedInteractionRequest = {
    model,
    input: sanitizedInputs,
    response_format: videoFormat,
  };
  if (previousInteractionId) {
    sanitized.previous_interaction_id = previousInteractionId;
  }

  return {
    ok: true,
    value: {
      sanitized,
      category: "video",
      creditCost,
    },
  };
}

async function checkAndIncrementRateLimit(
  db: D1Database,
  bucketKey: string,
  limit: number,
  windowSec: number
): Promise<{ allowed: boolean; retryAfterSec: number }> {
  const nowSec = Math.floor(Date.now() / 1000);
  const newWindowEnd = nowSec + windowSec;

  const row = await db
    .prepare(
      `INSERT INTO rate_limits (bucket_key, count, window_end)
       VALUES (?1, 1, ?2)
       ON CONFLICT(bucket_key) DO UPDATE SET
         count = CASE WHEN window_end <= ?3 THEN 1 ELSE count + 1 END,
         window_end = CASE WHEN window_end <= ?3 THEN ?2 ELSE window_end END
       RETURNING count, window_end`
    )
    .bind(bucketKey, newWindowEnd, nowSec)
    .first<{ count: number; window_end: number }>();

  const count = row?.count ?? 1;
  const windowEnd = row?.window_end ?? newWindowEnd;
  return {
    allowed: count <= limit,
    retryAfterSec: Math.max(1, windowEnd - nowSec),
  };
}

async function ensureUserCreditAccount(
  db: D1Database,
  uid: string,
  email: string | undefined,
  starterCredits: number,
  admin: boolean
): Promise<UserCreditRow> {
  const nowMs = Date.now();
  const initialPlan = admin ? "admin" : "free";
  await db
    .prepare(
      `INSERT INTO user_credits (uid, email, plan, credits_balance, updated_at)
       VALUES (?1, ?2, ?3, ?4, ?5)
       ON CONFLICT(uid) DO NOTHING`
    )
    .bind(uid, email ?? null, initialPlan, starterCredits, nowMs)
    .run();

  const row = await db
    .prepare("SELECT uid, plan, credits_balance FROM user_credits WHERE uid = ?1")
    .bind(uid)
    .first<UserCreditRow>();

  return (
    row ?? {
      uid,
      plan: initialPlan,
      credits_balance: starterCredits,
    }
  );
}

async function debitUserCredits(
  db: D1Database,
  uid: string,
  cost: number
): Promise<{ debited: boolean; remaining: number }> {
  const nowMs = Date.now();
  const updated = await db
    .prepare(
      `UPDATE user_credits
       SET credits_balance = credits_balance - ?1, updated_at = ?2
       WHERE uid = ?3 AND credits_balance >= ?1
       RETURNING credits_balance`
    )
    .bind(cost, nowMs, uid)
    .first<{ credits_balance: number }>();

  if (updated) {
    return { debited: true, remaining: updated.credits_balance };
  }

  const current = await db
    .prepare("SELECT credits_balance FROM user_credits WHERE uid = ?1")
    .bind(uid)
    .first<{ credits_balance: number }>();
  return { debited: false, remaining: current?.credits_balance ?? 0 };
}

async function refundUserCredits(
  db: D1Database,
  uid: string,
  cost: number
): Promise<void> {
  await db
    .prepare(
      `UPDATE user_credits
       SET credits_balance = credits_balance + ?1, updated_at = ?2
       WHERE uid = ?3`
    )
    .bind(cost, Date.now(), uid)
    .run();
}

async function recordUsageLedger(
  db: D1Database,
  uid: string,
  model: string,
  cost: number,
  status: string
): Promise<void> {
  await db
    .prepare(
      `INSERT INTO usage_ledger (id, uid, model, cost_credits, status, created_at)
       VALUES (?1, ?2, ?3, ?4, ?5, ?6)`
    )
    .bind(crypto.randomUUID(), uid, model, cost, status, Date.now())
    .run();
}

function parsePositiveInt(raw: string | undefined, fallback: number): number {
  if (!raw) return fallback;
  const parsed = Number(raw);
  if (!Number.isFinite(parsed) || parsed <= 0) return fallback;
  return Math.round(parsed);
}

function parseDiscountPercent(raw: string | undefined, fallback: number): number {
  if (!raw) return fallback;
  const parsed = Number(raw);
  if (!Number.isFinite(parsed)) return fallback;
  return Math.min(80, Math.max(0, Math.round(parsed)));
}

function computeAnnualPriceCents(
  monthlyPriceCents: number,
  discountPercent: number
): number {
  const discounted = (monthlyPriceCents * 12 * (100 - discountPercent)) / 100;
  return Math.round(discounted / 10) * 10;
}

function buildBillingCatalog(env: WorkerEnv): {
  annualDiscountPercent: number;
  plans: BillingPlanCatalogItem[];
  creditPacks: CreditPackCatalogItem[];
} {
  const annualDiscountPercent = parseDiscountPercent(
    env.ANNUAL_DISCOUNT_PERCENT,
    20
  );
  const creatorMonthly = parsePositiveInt(env.PLAN_CREATOR_PRICE_CENTS, 1990);
  const proMonthly = parsePositiveInt(env.PLAN_PRO_PRICE_CENTS, 3990);
  const studioMonthly = parsePositiveInt(env.PLAN_STUDIO_PRICE_CENTS, 7990);

  const creatorAnnual = computeAnnualPriceCents(
    creatorMonthly,
    annualDiscountPercent
  );
  const proAnnual = computeAnnualPriceCents(proMonthly, annualDiscountPercent);
  const studioAnnual = computeAnnualPriceCents(
    studioMonthly,
    annualDiscountPercent
  );

  const plans: BillingPlanCatalogItem[] = [
    {
      id: "creator",
      name: "Creator",
      tagline: "Ideal para criadores consistentes no Reels, Shorts e TikTok.",
      monthlyCredits: PLAN_MONTHLY_CREDITS.creator,
      monthlyPriceCents: creatorMonthly,
      annualPriceCents: creatorAnnual,
      annualMonthlyEquivalentCents: Math.round(creatorAnnual / 12),
      annualTotalCredits: PLAN_MONTHLY_CREDITS.creator * 12,
      highlighted: false,
      features: [
        "50 créditos IA/mês (até 25 imagens 2K)",
        "Sem links patrocinados (Zero Anúncios)",
        "Editor local, AutoCut e legendas ilimitados",
        "Roteiros IA Gemini sem consumo de créditos",
      ],
    },
    {
      id: "pro",
      name: "Pro",
      tagline: "Mais equilíbrio para quem produz vídeos com IA toda semana.",
      monthlyCredits: PLAN_MONTHLY_CREDITS.pro,
      monthlyPriceCents: proMonthly,
      annualPriceCents: proAnnual,
      annualMonthlyEquivalentCents: Math.round(proAnnual / 12),
      annualTotalCredits: PLAN_MONTHLY_CREDITS.pro * 12,
      badge: "MAIS POPULAR",
      highlighted: true,
      features: [
        "120 créditos IA/mês (imagens 2K e vídeos IA)",
        "Sem links patrocinados (Zero Anúncios)",
        "Até 5 vídeos 720p ou 30 vídeos 360p rápidos",
        "Fila prioritária no proxy FPedit IA",
      ],
    },
    {
      id: "studio",
      name: "Studio",
      tagline: "Potência máxima para agências, recrutadores e equipes criativas.",
      monthlyCredits: PLAN_MONTHLY_CREDITS.studio,
      monthlyPriceCents: studioMonthly,
      annualPriceCents: studioAnnual,
      annualMonthlyEquivalentCents: Math.round(studioAnnual / 12),
      annualTotalCredits: PLAN_MONTHLY_CREDITS.studio * 12,
      badge: "AGÊNCIAS & PROS",
      highlighted: false,
      features: [
        "260 créditos IA/mês de alto volume",
        "Sem links patrocinados (Zero Anúncios)",
        "Ideal para campanhas recorrentes e clientes",
        "Melhor custo por crédito entre os planos",
      ],
    },
  ];

  const creditPacks: CreditPackCatalogItem[] = [
    {
      id: "pack_30",
      name: "+30 Créditos IA",
      credits: 30,
      priceCents: 1290,
      highlighted: false,
    },
    {
      id: "pack_80",
      name: "+80 Créditos IA",
      credits: 80,
      priceCents: 2790,
      badge: "MELHOR CUSTO",
      highlighted: true,
    },
    {
      id: "pack_200",
      name: "+200 Créditos IA",
      credits: 200,
      priceCents: 5990,
      highlighted: false,
    },
  ];

  return { annualDiscountPercent, plans, creditPacks };
}

function normalizeInfinitePayHandle(env: WorkerEnv): string {
  return (env.INFINITEPAY_HANDLE ?? "").trim().replace(/^[$@]+/, "");
}

function getInfinitePayBaseUrl(env: WorkerEnv): string {
  const configured = (env.INFINITEPAY_API_BASE_URL ?? "")
    .trim()
    .replace(/\/+$/, "");
  return configured || DEFAULT_INFINITEPAY_API_BASE;
}

function buildInfinitePayCandidateUrls(
  env: WorkerEnv,
  path: "/links" | "/payment_check"
): string[] {
  const baseUrl = getInfinitePayBaseUrl(env);
  const primary = `${baseUrl}${path}`;
  const isDefaultBase = baseUrl === DEFAULT_INFINITEPAY_API_BASE;
  const legacy = `${LEGACY_INFINITEPAY_CHECKOUT_BASE}${path}`;
  if (isDefaultBase && primary !== legacy) {
    return [primary, legacy];
  }
  return [primary];
}

function buildInfinitePayHeaders(env: WorkerEnv): Record<string, string> {
  const headers: Record<string, string> = {
    "Content-Type": "application/json",
    Accept: "application/json",
  };
  const apiKey = (env.INFINITEPAY_API_KEY ?? "").trim();
  if (apiKey.length > 0) {
    headers["X-Api-Key"] = apiKey;
  }
  return headers;
}

function sanitizeInfinitePayReceiptUrl(
  rawUrl: string | null | undefined
): string | null {
  if (!rawUrl || rawUrl.trim().length === 0) return null;
  try {
    const parsed = new URL(rawUrl.trim());
    if (parsed.protocol !== "https:") return null;
    const host = parsed.hostname.toLowerCase();
    const isInfinitePayHost =
      host === "infinitepay.io" ||
      host.endsWith(".infinitepay.io") ||
      host === "infinitepay.com.br" ||
      host.endsWith(".infinitepay.com.br");
    return isInfinitePayHost ? parsed.toString() : null;
  } catch {
    return null;
  }
}

function sanitizeCheckoutUrl(rawUrl: unknown): string | null {
  if (typeof rawUrl !== "string" || rawUrl.trim().length === 0) return null;
  try {
    const parsed = new URL(rawUrl.trim());
    if (parsed.protocol !== "https:") return null;
    return parsed.toString();
  } catch {
    return null;
  }
}

function escapeHtml(raw: string): string {
  return raw
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function constantTimeEquals(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let mismatch = 0;
  for (let i = 0; i < a.length; i++) {
    mismatch |= a.charCodeAt(i) ^ b.charCodeAt(i);
  }
  return mismatch === 0;
}

async function ensureBillingTables(db: D1Database): Promise<void> {
  if (billingSchemaReady) return;
  await db
    .prepare(
      `CREATE TABLE IF NOT EXISTS user_subscriptions (
        uid TEXT PRIMARY KEY,
        plan_id TEXT NOT NULL,
        billing_cycle TEXT NOT NULL,
        status TEXT NOT NULL,
        started_at INTEGER NOT NULL,
        expires_at INTEGER NOT NULL,
        last_order_nsu TEXT,
        updated_at INTEGER NOT NULL
      )`
    )
    .run();

  await db
    .prepare(
      `CREATE TABLE IF NOT EXISTS billing_orders (
        order_nsu TEXT PRIMARY KEY,
        uid TEXT NOT NULL,
        email TEXT,
        plan_id TEXT NOT NULL,
        billing_cycle TEXT NOT NULL,
        amount_cents INTEGER NOT NULL,
        credits_to_grant INTEGER NOT NULL,
        duration_days INTEGER NOT NULL,
        status TEXT NOT NULL,
        checkout_url TEXT,
        invoice_slug TEXT,
        transaction_nsu TEXT,
        capture_method TEXT,
        paid_amount_cents INTEGER,
        receipt_url TEXT,
        created_at INTEGER NOT NULL,
        paid_at INTEGER,
        updated_at INTEGER NOT NULL
      )`
    )
    .run();

  await db
    .prepare(
      `CREATE INDEX IF NOT EXISTS idx_billing_orders_uid_created
       ON billing_orders (uid, created_at DESC)`
    )
    .run();

  billingSchemaReady = true;
}

async function reconcileUserAccount(
  db: D1Database,
  uid: string,
  email: string | undefined,
  starterCredits: number,
  admin: boolean
): Promise<ReconciledAccountState> {
  await ensureBillingTables(db);
  const account = await ensureUserCreditAccount(
    db,
    uid,
    email,
    starterCredits,
    admin
  );

  const sub = await db
    .prepare(
      `SELECT uid, plan_id, billing_cycle, status, started_at, expires_at, last_order_nsu, updated_at
       FROM user_subscriptions
       WHERE uid = ?1`
    )
    .bind(uid)
    .first<UserSubscriptionRow>();

  const nowMs = Date.now();
  let currentPlan = account.plan;
  let subscriptionStatus = sub?.status ?? (admin || currentPlan === "admin" ? "active" : "none");
  let billingCycle = sub?.billing_cycle ?? "monthly";
  let expiresAt: number | null = sub?.expires_at ?? null;

  if (
    sub &&
    sub.status === "active" &&
    sub.expires_at > 0 &&
    sub.expires_at <= nowMs
  ) {
    subscriptionStatus = "expired";
    await db
      .prepare(
        `UPDATE user_subscriptions
         SET status = 'expired', updated_at = ?1
         WHERE uid = ?2`
      )
      .bind(nowMs, uid)
      .run();

    if (!admin && currentPlan !== "admin") {
      currentPlan = "free";
      await db
        .prepare(
          `UPDATE user_credits
           SET plan = 'free', updated_at = ?1
           WHERE uid = ?2 AND plan != 'admin'`
        )
        .bind(nowMs, uid)
        .run();
    }
  }

  const resolvedPlan = admin || currentPlan === "admin" ? "admin" : currentPlan;
  if (resolvedPlan === "admin") {
    subscriptionStatus = "active";
  }

  return {
    uid,
    plan: resolvedPlan,
    creditsBalance: account.credits_balance,
    monthlyQuota: PLAN_MONTHLY_CREDITS[resolvedPlan] ?? 0,
    isAdmin: resolvedPlan === "admin",
    billingCycle,
    subscriptionStatus,
    expiresAt: expiresAt && expiresAt > 0 ? expiresAt : null,
  };
}

async function createInfinitePayCheckoutLink(
  env: WorkerEnv,
  params: {
    orderNsu: string;
    description: string;
    amountCents: number;
    redirectUrl: string;
    webhookUrl: string;
    customerName?: string;
    customerEmail?: string;
  }
): Promise<{ ok: true; checkoutUrl: string } | { ok: false; status: number; error: string }> {
  const handle = normalizeInfinitePayHandle(env);
  if (!handle) {
    return {
      ok: false,
      status: 503,
      error: "Checkout InfinitePay aguardando configuração da InfiniteTag/API no servidor.",
    };
  }

  const basePayload: Record<string, unknown> = {
    handle,
    order_nsu: params.orderNsu,
    redirect_url: params.redirectUrl,
    webhook_url: params.webhookUrl,
    items: [
      {
        description: params.description,
        price: params.amountCents,
        quantity: 1,
      },
    ],
  };

  const hasCustomer =
    (params.customerName && params.customerName.trim().length > 0) ||
    (params.customerEmail && params.customerEmail.trim().length > 0);

  const customerPayload: Record<string, string> = {};
  if (params.customerName && params.customerName.trim().length > 0) {
    customerPayload.name = params.customerName.trim().slice(0, 120);
  }
  if (params.customerEmail && params.customerEmail.trim().length > 0) {
    customerPayload.email = params.customerEmail.trim().slice(0, 160);
  }

  const headers = buildInfinitePayHeaders(env);
  const urls = buildInfinitePayCandidateUrls(env, "/links");
  let lastStatus = 502;
  let lastError = "Não foi possível gerar o link de pagamento InfinitePay.";

  for (let i = 0; i < urls.length; i++) {
    const endpoint = urls[i];
    const payloadsToTry = hasCustomer
      ? [{ ...basePayload, customer: customerPayload }, basePayload]
      : [basePayload];

    let shouldTryNextEndpoint = false;

    for (let j = 0; j < payloadsToTry.length; j++) {
      const attemptPayload = payloadsToTry[j];
      try {
        const res = await fetch(endpoint, {
          method: "POST",
          headers,
          body: JSON.stringify(attemptPayload),
        });

        const rawText = await res.text();
        let parsed: Record<string, unknown> = {};
        try {
          const maybeJson: unknown = JSON.parse(rawText);
          if (maybeJson && typeof maybeJson === "object" && !Array.isArray(maybeJson)) {
            parsed = maybeJson as Record<string, unknown>;
          }
        } catch {
          // Resposta não-JSON tratada abaixo
        }

        if (res.ok) {
          const checkoutUrl = sanitizeCheckoutUrl(parsed.url);
          if (checkoutUrl) {
            return { ok: true, checkoutUrl };
          }
          lastStatus = 502;
          lastError = "A InfinitePay retornou uma resposta sem URL de checkout válida.";
          break;
        }

        lastStatus = res.status;
        const messageCandidate =
          typeof parsed.message === "string"
            ? parsed.message
            : typeof parsed.error === "string"
              ? parsed.error
              : rawText.slice(0, 220);
        if (messageCandidate) {
          lastError = `InfinitePay (${res.status}): ${messageCandidate}`;
        }

        // Se customer opcional causou 400/422, tenta novamente sem customer
        if (j === 0 && hasCustomer && (res.status === 400 || res.status === 422)) {
          continue;
        }

        // Se o endpoint primário retornou 404, tenta o alias legado da API
        if (res.status === 404 && i < urls.length - 1) {
          shouldTryNextEndpoint = true;
          break;
        }

        return { ok: false, status: lastStatus, error: lastError };
      } catch (err) {
        lastStatus = 502;
        lastError =
          err instanceof Error
            ? `Falha de rede ao conectar à InfinitePay: ${err.message}`
            : "Falha de rede ao conectar à InfinitePay.";
        if (i < urls.length - 1) {
          shouldTryNextEndpoint = true;
          break;
        }
      }
    }

    if (!shouldTryNextEndpoint) {
      break;
    }
  }

  return { ok: false, status: lastStatus, error: lastError };
}

async function verifyInfinitePayPayment(
  env: WorkerEnv,
  params: {
    orderNsu: string;
    slug?: string | null;
    transactionNsu?: string | null;
  }
): Promise<InfinitePayCheckResult> {
  const handle = normalizeInfinitePayHandle(env);
  if (!handle) {
    return {
      ok: false,
      paid: false,
      amount: null,
      paidAmount: null,
      installments: null,
      captureMethod: null,
      receiptUrl: null,
      error: "InfinitePay não configurada no servidor.",
    };
  }

  const slug = params.slug?.trim() || "";
  const transactionNsu = params.transactionNsu?.trim() || "";
  if (!slug && !transactionNsu) {
    return {
      ok: false,
      paid: false,
      amount: null,
      paidAmount: null,
      installments: null,
      captureMethod: null,
      receiptUrl: null,
      error: "Aguardando retorno da InfinitePay com identificador da fatura.",
    };
  }

  const payload: Record<string, string> = {
    handle,
    order_nsu: params.orderNsu,
  };
  if (slug) payload.slug = slug;
  if (transactionNsu) payload.transaction_nsu = transactionNsu;

  const headers = buildInfinitePayHeaders(env);
  const urls = buildInfinitePayCandidateUrls(env, "/payment_check");
  let lastError = "Não foi possível verificar o pagamento na InfinitePay.";

  for (let i = 0; i < urls.length; i++) {
    try {
      const res = await fetch(urls[i], {
        method: "POST",
        headers,
        body: JSON.stringify(payload),
      });

      if (res.status === 404 && i < urls.length - 1) {
        continue;
      }

      const rawText = await res.text();
      let parsed: Record<string, unknown> = {};
      try {
        const maybeJson: unknown = JSON.parse(rawText);
        if (maybeJson && typeof maybeJson === "object" && !Array.isArray(maybeJson)) {
          parsed = maybeJson as Record<string, unknown>;
        }
      } catch {
        // Ignora corpo não-JSON
      }

      if (!res.ok) {
        lastError =
          typeof parsed.message === "string"
            ? parsed.message
            : typeof parsed.error === "string"
              ? parsed.error
              : `InfinitePay payment_check (${res.status})`;
        return {
          ok: false,
          paid: false,
          amount: null,
          paidAmount: null,
          installments: null,
          captureMethod: null,
          receiptUrl: null,
          error: lastError,
        };
      }

      const paid = parsed.paid === true;
      const amount =
        typeof parsed.amount === "number" && Number.isFinite(parsed.amount)
          ? Math.round(parsed.amount)
          : null;
      const paidAmount =
        typeof parsed.paid_amount === "number" && Number.isFinite(parsed.paid_amount)
          ? Math.round(parsed.paid_amount)
          : null;
      const installments =
        typeof parsed.installments === "number" && Number.isFinite(parsed.installments)
          ? Math.round(parsed.installments)
          : null;
      const captureMethod =
        typeof parsed.capture_method === "string"
          ? parsed.capture_method.slice(0, 64)
          : null;
      const receiptUrl = sanitizeInfinitePayReceiptUrl(
        typeof parsed.receipt_url === "string" ? parsed.receipt_url : null
      );

      return {
        ok: true,
        paid,
        amount,
        paidAmount,
        installments,
        captureMethod,
        receiptUrl,
      };
    } catch (err) {
      lastError =
        err instanceof Error ? err.message : "Erro de comunicação com a InfinitePay.";
      if (i < urls.length - 1) {
        continue;
      }
    }
  }

  return {
    ok: false,
    paid: false,
    amount: null,
    paidAmount: null,
    installments: null,
    captureMethod: null,
    receiptUrl: null,
    error: lastError,
  };
}

async function persistOrderMetadata(
  db: D1Database,
  orderNsu: string,
  meta: InfinitePayPaymentMeta
): Promise<void> {
  await db
    .prepare(
      `UPDATE billing_orders
       SET invoice_slug = COALESCE(?2, invoice_slug),
           transaction_nsu = COALESCE(?3, transaction_nsu),
           capture_method = COALESCE(?4, capture_method),
           receipt_url = COALESCE(?5, receipt_url),
           updated_at = ?6
       WHERE order_nsu = ?1`
    )
    .bind(
      orderNsu,
      meta.invoiceSlug ?? null,
      meta.transactionNsu ?? null,
      meta.captureMethod ?? null,
      sanitizeInfinitePayReceiptUrl(meta.receiptUrl) ?? null,
      Date.now()
    )
    .run();
}

async function fulfillBillingOrderAtomically(
  db: D1Database,
  orderNsu: string,
  meta: InfinitePayPaymentMeta
): Promise<{ fulfilled: boolean; order: BillingOrderRow | null }> {
  await ensureBillingTables(db);
  const nowMs = Date.now();
  const safeReceiptUrl = sanitizeInfinitePayReceiptUrl(meta.receiptUrl);

  const transitioned = await db
    .prepare(
      `UPDATE billing_orders
       SET status = 'paid',
           invoice_slug = COALESCE(?2, invoice_slug),
           transaction_nsu = COALESCE(?3, transaction_nsu),
           capture_method = COALESCE(?4, capture_method),
           paid_amount_cents = COALESCE(?5, paid_amount_cents),
           receipt_url = COALESCE(?6, receipt_url),
           paid_at = ?7,
           updated_at = ?7
       WHERE order_nsu = ?1 AND status != 'paid'
       RETURNING order_nsu, uid, email, plan_id, billing_cycle, amount_cents,
                 credits_to_grant, duration_days, status, checkout_url,
                 invoice_slug, transaction_nsu, capture_method, paid_amount_cents,
                 receipt_url, created_at, paid_at, updated_at`
    )
    .bind(
      orderNsu,
      meta.invoiceSlug ?? null,
      meta.transactionNsu ?? null,
      meta.captureMethod ?? null,
      meta.paidAmountCents ?? null,
      safeReceiptUrl,
      nowMs
    )
    .first<BillingOrderRow>();

  if (!transitioned) {
    const existing = await db
      .prepare(
        `SELECT order_nsu, uid, email, plan_id, billing_cycle, amount_cents,
                credits_to_grant, duration_days, status, checkout_url,
                invoice_slug, transaction_nsu, capture_method, paid_amount_cents,
                receipt_url, created_at, paid_at, updated_at
         FROM billing_orders
         WHERE order_nsu = ?1`
      )
      .bind(orderNsu)
      .first<BillingOrderRow>();
    return { fulfilled: false, order: existing ?? null };
  }

  // Garante linha em user_credits sem conceder créditos extras de boas-vindas em dobro
  await db
    .prepare(
      `INSERT INTO user_credits (uid, email, plan, credits_balance, updated_at)
       VALUES (?1, ?2, 'free', 0, ?3)
       ON CONFLICT(uid) DO NOTHING`
    )
    .bind(transitioned.uid, transitioned.email ?? null, nowMs)
    .run();

  if (transitioned.billing_cycle === "one_time") {
    await db
      .prepare(
        `UPDATE user_credits
         SET credits_balance = credits_balance + ?1,
             updated_at = ?2
         WHERE uid = ?3`
      )
      .bind(transitioned.credits_to_grant, nowMs, transitioned.uid)
      .run();
  } else {
    const existingSub = await db
      .prepare(
        `SELECT uid, plan_id, billing_cycle, status, started_at, expires_at, last_order_nsu, updated_at
         FROM user_subscriptions
         WHERE uid = ?1`
      )
      .bind(transitioned.uid)
      .first<UserSubscriptionRow>();

    const extendsCurrent =
      existingSub !== null &&
      existingSub.status === "active" &&
      existingSub.expires_at > nowMs &&
      existingSub.plan_id === transitioned.plan_id;

    const baseExpiryMs = extendsCurrent ? existingSub.expires_at : nowMs;
    const newExpiresAt = baseExpiryMs + transitioned.duration_days * DAY_MS;

    await db
      .prepare(
        `INSERT INTO user_subscriptions (uid, plan_id, billing_cycle, status, started_at, expires_at, last_order_nsu, updated_at)
         VALUES (?1, ?2, ?3, 'active', ?4, ?5, ?6, ?4)
         ON CONFLICT(uid) DO UPDATE SET
           plan_id = excluded.plan_id,
           billing_cycle = excluded.billing_cycle,
           status = 'active',
           started_at = CASE
             WHEN user_subscriptions.status = 'active'
               AND user_subscriptions.expires_at > excluded.updated_at
               AND user_subscriptions.plan_id = excluded.plan_id
             THEN user_subscriptions.started_at
             ELSE excluded.started_at
           END,
           expires_at = excluded.expires_at,
           last_order_nsu = excluded.last_order_nsu,
           updated_at = excluded.updated_at`
      )
      .bind(
        transitioned.uid,
        transitioned.plan_id,
        transitioned.billing_cycle,
        nowMs,
        newExpiresAt,
        transitioned.order_nsu
      )
      .run();

    await db
      .prepare(
        `UPDATE user_credits
         SET credits_balance = credits_balance + ?1,
             plan = CASE WHEN plan = 'admin' THEN 'admin' ELSE ?2 END,
             updated_at = ?3
         WHERE uid = ?4`
      )
      .bind(
        transitioned.credits_to_grant,
        transitioned.plan_id,
        nowMs,
        transitioned.uid
      )
      .run();
  }

  try {
    await recordUsageLedger(
      db,
      transitioned.uid,
      `billing:${transitioned.plan_id}:${transitioned.billing_cycle}`,
      -transitioned.credits_to_grant,
      "billing_paid"
    );
  } catch (err) {
    console.warn(
      JSON.stringify({
        event: "billing_ledger_warning",
        orderNsu,
        error: err instanceof Error ? err.message : String(err),
      })
    );
  }

  return { fulfilled: true, order: transitioned };
}

function serializeBillingOrder(order: BillingOrderRow): Record<string, unknown> {
  return {
    orderNsu: order.order_nsu,
    planId: order.plan_id,
    billingCycle: order.billing_cycle,
    amountCents: order.amount_cents,
    creditsToGrant: order.credits_to_grant,
    status: order.status,
    captureMethod: order.capture_method,
    receiptUrl: sanitizeInfinitePayReceiptUrl(order.receipt_url),
    createdAt: order.created_at,
    paidAt: order.paid_at,
  };
}

function renderReturnHtml(params: {
  title: string;
  subtitle: string;
  statusKind: "paid" | "pending" | "error";
  orderNsu: string;
  captureMethod: string | null;
  receiptUrl: string | null;
}): Response {
  const accentColor =
    params.statusKind === "paid"
      ? "#00D8F5"
      : params.statusKind === "pending"
        ? "#FFB74D"
        : "#FF6B6B";
  const badgeLabel =
    params.statusKind === "paid"
      ? "PAGAMENTO CONFIRMADO"
      : params.statusKind === "pending"
        ? "VERIFICANDO PAGAMENTO"
        : "ATENÇÃO NO CHECKOUT";
  const safeReceipt = sanitizeInfinitePayReceiptUrl(params.receiptUrl);
  const methodLabel =
    params.captureMethod === "pix"
      ? "Pix"
      : params.captureMethod === "credit_card"
        ? "Cartão de Crédito"
        : params.captureMethod
          ? escapeHtml(params.captureMethod)
          : null;

  const receiptBlock = safeReceipt
    ? `<a class="btn-secondary" href="${escapeHtml(safeReceipt)}" target="_blank" rel="noopener noreferrer">Ver comprovante InfinitePay</a>`
    : "";

  const metaLines: string[] = [];
  if (params.orderNsu) {
    metaLines.push(
      `<div class="meta-row"><span>Pedido</span><strong>${escapeHtml(params.orderNsu)}</strong></div>`
    );
  }
  if (methodLabel) {
    metaLines.push(
      `<div class="meta-row"><span>Método</span><strong>${methodLabel}</strong></div>`
    );
  }

  const html = `<!doctype html>
<html lang="pt-BR">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>FPedit — ${escapeHtml(params.title)}</title>
  <style>
    * { box-sizing: border-box; margin: 0; padding: 0; }
    body {
      background: #0A0B0E;
      color: #FFFFFF;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 24px;
    }
    .card {
      width: 100%;
      max-width: 420px;
      background: #14161D;
      border: 1px solid #232634;
      border-radius: 24px;
      padding: 28px 24px;
      text-align: center;
    }
    .badge {
      display: inline-block;
      padding: 6px 12px;
      border-radius: 999px;
      font-size: 11px;
      font-weight: 800;
      letter-spacing: 0.6px;
      color: ${accentColor};
      background: rgba(255,255,255,0.05);
      border: 1px solid ${accentColor};
      margin-bottom: 18px;
    }
    h1 {
      font-size: 22px;
      line-height: 1.25;
      margin-bottom: 10px;
    }
    p {
      color: #9AA2B7;
      font-size: 14px;
      line-height: 1.5;
      margin-bottom: 20px;
    }
    .meta {
      background: #0E1016;
      border: 1px solid #232634;
      border-radius: 14px;
      padding: 12px 14px;
      margin-bottom: 20px;
      text-align: left;
    }
    .meta-row {
      display: flex;
      justify-content: space-between;
      gap: 12px;
      font-size: 12px;
      color: #9AA2B7;
      padding: 4px 0;
    }
    .meta-row strong {
      color: #FFFFFF;
      word-break: break-all;
      text-align: right;
    }
    .btn-primary {
      display: block;
      width: 100%;
      border: 0;
      border-radius: 999px;
      background: #00D8F5;
      color: #061318;
      font-weight: 800;
      font-size: 14px;
      padding: 14px 18px;
      cursor: pointer;
      margin-bottom: 10px;
    }
    .btn-secondary {
      display: block;
      width: 100%;
      text-decoration: none;
      border-radius: 999px;
      border: 1px solid #2F3448;
      color: #FFFFFF;
      font-weight: 600;
      font-size: 13px;
      padding: 12px 18px;
      margin-bottom: 12px;
    }
    .hint {
      font-size: 12px;
      color: #707891;
      margin-bottom: 0;
    }
  </style>
</head>
<body>
  <main class="card">
    <div class="badge">${badgeLabel}</div>
    <h1>${escapeHtml(params.title)}</h1>
    <p>${escapeHtml(params.subtitle)}</p>
    ${metaLines.length > 0 ? `<div class="meta">${metaLines.join("")}</div>` : ""}
    <button class="btn-primary" type="button" onclick="window.close()">Voltar ao FPedit</button>
    ${receiptBlock}
    <p class="hint">Se a aba não fechar automaticamente, toque no botão X no canto superior esquerdo para retornar ao aplicativo.</p>
  </main>
</body>
</html>`;

  return new Response(html, {
    status: 200,
    headers: {
      "Content-Type": "text/html; charset=utf-8",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
    },
  });
}

async function handleInfinitePayWebhook(
  request: Request,
  env: WorkerEnv
): Promise<Response> {
  const url = new URL(request.url);
  const webhookSecret = (env.INFINITEPAY_WEBHOOK_SECRET ?? "").trim();
  if (webhookSecret.length > 0) {
    const providedToken = url.searchParams.get("token")?.trim() ?? "";
    if (!providedToken || !constantTimeEquals(providedToken, webhookSecret)) {
      console.warn(JSON.stringify({ event: "infinitepay_webhook_invalid_token" }));
      return jsonResponse({ error: "Invalid webhook token" }, 401);
    }
  }

  const bodyRead = await readBoundedText(request, MAX_WEBHOOK_BODY_BYTES);
  if (bodyRead.tooLarge) {
    return jsonResponse({ error: "Webhook payload too large" }, 413);
  }

  let body: Record<string, unknown>;
  try {
    const parsed: unknown = JSON.parse(bodyRead.text ?? "");
    if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
      return jsonResponse({ error: "Invalid webhook payload" }, 400);
    }
    body = parsed as Record<string, unknown>;
  } catch {
    return jsonResponse({ error: "Invalid JSON" }, 400);
  }

  const orderNsu =
    typeof body.order_nsu === "string" ? body.order_nsu.trim() : "";
  if (!orderNsu) {
    return jsonResponse({ ok: true, matched: false }, 200);
  }

  await ensureBillingTables(env.CREDITS_DB);
  const order = await env.CREDITS_DB.prepare(
    `SELECT order_nsu, uid, email, plan_id, billing_cycle, amount_cents,
            credits_to_grant, duration_days, status, checkout_url,
            invoice_slug, transaction_nsu, capture_method, paid_amount_cents,
            receipt_url, created_at, paid_at, updated_at
     FROM billing_orders
     WHERE order_nsu = ?1`
  )
    .bind(orderNsu)
    .first<BillingOrderRow>();

  if (!order) {
    console.warn(
      JSON.stringify({ event: "infinitepay_webhook_unknown_order", orderNsu })
    );
    return jsonResponse({ ok: true, matched: false }, 200);
  }

  const invoiceSlug =
    typeof body.invoice_slug === "string" && body.invoice_slug.trim()
      ? body.invoice_slug.trim()
      : typeof body.slug === "string" && body.slug.trim()
        ? body.slug.trim()
        : order.invoice_slug;
  const transactionNsu =
    typeof body.transaction_nsu === "string" && body.transaction_nsu.trim()
      ? body.transaction_nsu.trim()
      : order.transaction_nsu;
  const captureMethod =
    typeof body.capture_method === "string" && body.capture_method.trim()
      ? body.capture_method.trim()
      : order.capture_method;
  const receiptUrl = sanitizeInfinitePayReceiptUrl(
    typeof body.receipt_url === "string" ? body.receipt_url : order.receipt_url
  );

  await persistOrderMetadata(env.CREDITS_DB, orderNsu, {
    invoiceSlug,
    transactionNsu,
    captureMethod,
    receiptUrl,
  });

  if (order.status === "paid") {
    return jsonResponse({ ok: true, matched: true, alreadyPaid: true }, 200);
  }

  // Nunca libera apenas pelo webhook cru: confirma servidor-a-servidor na InfinitePay
  const check = await verifyInfinitePayPayment(env, {
    orderNsu,
    slug: invoiceSlug,
    transactionNsu,
  });

  if (!check.ok) {
    console.warn(
      JSON.stringify({
        event: "infinitepay_webhook_check_failed",
        orderNsu,
        error: check.error,
      })
    );
    return jsonResponse({ ok: true, matched: true, verified: false }, 200);
  }

  const amountValid =
    check.paidAmount === null || check.paidAmount >= order.amount_cents;

  if (check.paid && amountValid) {
    const result = await fulfillBillingOrderAtomically(env.CREDITS_DB, orderNsu, {
      invoiceSlug,
      transactionNsu,
      captureMethod: check.captureMethod ?? captureMethod,
      paidAmountCents: check.paidAmount,
      receiptUrl: check.receiptUrl ?? receiptUrl,
    });
    console.log(
      JSON.stringify({
        event: "infinitepay_webhook_fulfilled",
        orderNsu,
        uid: order.uid,
        fulfilled: result.fulfilled,
      })
    );
    return jsonResponse(
      { ok: true, matched: true, paid: true, fulfilled: result.fulfilled },
      200
    );
  }

  return jsonResponse({ ok: true, matched: true, paid: false }, 200);
}

async function handleBillingReturn(
  request: Request,
  env: WorkerEnv
): Promise<Response> {
  const url = new URL(request.url);
  const orderNsu = url.searchParams.get("order_nsu")?.trim() ?? "";
  const slug =
    url.searchParams.get("slug")?.trim() ||
    url.searchParams.get("invoice_slug")?.trim() ||
    null;
  const transactionNsu = url.searchParams.get("transaction_nsu")?.trim() || null;
  const captureMethod = url.searchParams.get("capture_method")?.trim() || null;
  const receiptUrl = sanitizeInfinitePayReceiptUrl(
    url.searchParams.get("receipt_url")
  );

  if (!orderNsu) {
    return renderReturnHtml({
      title: "Retorne ao FPedit",
      subtitle:
        "Finalize ou verifique o status do seu plano diretamente na tela de assinaturas do aplicativo.",
      statusKind: "pending",
      orderNsu: "",
      captureMethod,
      receiptUrl,
    });
  }

  await ensureBillingTables(env.CREDITS_DB);
  const order = await env.CREDITS_DB.prepare(
    `SELECT order_nsu, uid, email, plan_id, billing_cycle, amount_cents,
            credits_to_grant, duration_days, status, checkout_url,
            invoice_slug, transaction_nsu, capture_method, paid_amount_cents,
            receipt_url, created_at, paid_at, updated_at
     FROM billing_orders
     WHERE order_nsu = ?1`
  )
    .bind(orderNsu)
    .first<BillingOrderRow>();

  if (!order) {
    return renderReturnHtml({
      title: "Pedido não encontrado",
      subtitle:
        "Volte ao FPedit e confira seu histórico na página de Planos & Créditos.",
      statusKind: "error",
      orderNsu,
      captureMethod,
      receiptUrl,
    });
  }

  await persistOrderMetadata(env.CREDITS_DB, orderNsu, {
    invoiceSlug: slug,
    transactionNsu,
    captureMethod,
    receiptUrl,
  });

  if (order.status === "paid") {
    return renderReturnHtml({
      title: "Plano e créditos ativados!",
      subtitle:
        "Seu pagamento já foi confirmado. Volte ao FPedit para aproveitar seus novos recursos e créditos de IA.",
      statusKind: "paid",
      orderNsu,
      captureMethod: order.capture_method ?? captureMethod,
      receiptUrl: order.receipt_url ?? receiptUrl,
    });
  }

  const check = await verifyInfinitePayPayment(env, {
    orderNsu,
    slug: slug ?? order.invoice_slug,
    transactionNsu: transactionNsu ?? order.transaction_nsu,
  });

  const amountValid =
    check.paidAmount === null || check.paidAmount >= order.amount_cents;

  if (check.ok && check.paid && amountValid) {
    await fulfillBillingOrderAtomically(env.CREDITS_DB, orderNsu, {
      invoiceSlug: slug ?? order.invoice_slug,
      transactionNsu: transactionNsu ?? order.transaction_nsu,
      captureMethod: check.captureMethod ?? captureMethod,
      paidAmountCents: check.paidAmount,
      receiptUrl: check.receiptUrl ?? receiptUrl,
    });

    return renderReturnHtml({
      title: "Pagamento confirmado!",
      subtitle:
        "Seus créditos e benefícios foram liberados com sucesso. Toque abaixo para voltar ao FPedit.",
      statusKind: "paid",
      orderNsu,
      captureMethod: check.captureMethod ?? captureMethod,
      receiptUrl: check.receiptUrl ?? receiptUrl,
    });
  }

  return renderReturnHtml({
    title: "Confirmando seu pagamento",
    subtitle:
      "Recebemos seu retorno da InfinitePay. Assim que a transação for compensada (geralmente em segundos no Pix), o FPedit atualizará seu plano automaticamente.",
    statusKind: "pending",
    orderNsu,
    captureMethod: check.captureMethod ?? captureMethod,
    receiptUrl: check.receiptUrl ?? receiptUrl,
  });
}

function getCorsHeaders(request: Request, env: WorkerEnv): Record<string, string> {
  const origin = request.headers.get("Origin")?.trim() ?? "";
  if (!origin) return {};
  const allowedList = (env.CORS_ALLOWED_ORIGINS ?? "https://fpagency.com.br,https://www.fpagency.com.br")
    .split(",")
    .map((o) => o.trim())
    .filter(Boolean);
  if (!allowedList.includes(origin) && !allowedList.includes("*")) {
    return {};
  }
  return {
    "Access-Control-Allow-Origin": allowedList.includes("*") ? "*" : origin,
    "Access-Control-Allow-Methods": "GET, POST, PUT, OPTIONS",
    "Access-Control-Allow-Headers": "Authorization, Content-Type, X-Firebase-AppCheck, If-None-Match",
    "Access-Control-Expose-Headers": "ETag, X-Credits-Cost, X-Credits-Remaining",
    "Access-Control-Max-Age": "86400",
    Vary: "Origin",
  };
}

function withCors(response: Response, request: Request, env: WorkerEnv): Response {
  const cors = getCorsHeaders(request, env);
  if (Object.keys(cors).length === 0) return response;
  const headers = new Headers(response.headers);
  for (const [k, v] of Object.entries(cors)) {
    headers.set(k, v);
  }
  return new Response(response.body, {
    status: response.status,
    statusText: response.statusText,
    headers,
  });
}

async function ensureCreativeAssetsSchemaAndSeed(db: D1Database): Promise<void> {
  if (creativeAssetsReady) return;
  await db
    .prepare(
      `CREATE TABLE IF NOT EXISTS creative_assets (
        id TEXT PRIMARY KEY,
        type TEXT NOT NULL,
        name TEXT NOT NULL,
        category TEXT NOT NULL,
        badge TEXT,
        accent_hex TEXT NOT NULL,
        preview_colors_json TEXT NOT NULL,
        preview_text TEXT,
        is_pro INTEGER NOT NULL DEFAULT 0,
        version INTEGER NOT NULL DEFAULT 1,
        size_bytes INTEGER NOT NULL DEFAULT 0,
        sha256 TEXT,
        bundle_json TEXT NOT NULL,
        r2_key TEXT,
        extra_r2_key TEXT,
        extra_file_name TEXT,
        extra_content_type TEXT,
        is_active INTEGER NOT NULL DEFAULT 1,
        sort_order INTEGER NOT NULL DEFAULT 0,
        updated_at INTEGER NOT NULL
      )`
    )
    .run();

  await db
    .prepare(
      `CREATE INDEX IF NOT EXISTS idx_creative_assets_active_type_order
       ON creative_assets (is_active, type, sort_order)`
    )
    .run();

  const encoder = new TextEncoder();
  const stmt = db.prepare(
    `INSERT OR IGNORE INTO creative_assets (
       id, type, name, category, badge, accent_hex, preview_colors_json,
       preview_text, is_pro, version, size_bytes, bundle_json, is_active,
       sort_order, updated_at
     ) VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?10, ?11, ?12, 1, ?13, ?14)`
  );

  const batchStmts = CREATIVE_ASSETS_SEED.map((item) => {
    const bundleJson = JSON.stringify(item.bundle);
    const sizeBytes = encoder.encode(bundleJson).byteLength;
    return stmt.bind(
      item.id,
      item.type,
      item.name,
      item.category,
      item.badge,
      item.accentHex,
      JSON.stringify(item.previewColors),
      item.previewText,
      item.isPro ? 1 : 0,
      item.version,
      sizeBytes,
      bundleJson,
      item.sortOrder,
      CREATIVE_ASSETS_SEED_VERSION
    );
  });

  await db.batch(batchStmts);
  creativeAssetsReady = true;
}

function serializeCatalogAsset(row: CreativeAssetRow): Record<string, unknown> {
  let previewColors: string[] = [];
  try {
    const parsed: unknown = JSON.parse(row.preview_colors_json);
    if (Array.isArray(parsed)) {
      previewColors = parsed.filter((c): c is string => typeof c === "string");
    }
  } catch {
    previewColors = [row.accent_hex];
  }
  return {
    id: row.id,
    type: row.type,
    name: row.name,
    category: row.category,
    badge: row.badge,
    accentHex: row.accent_hex,
    previewColors,
    previewText: row.preview_text,
    isPro: row.is_pro === 1,
    version: row.version,
    sizeBytes: row.size_bytes,
    sha256: row.sha256,
    bundleUrl: `/v1/assets/download/${encodeURIComponent(row.id)}`,
    extraFileUrl: row.extra_r2_key ? `/v1/assets/file/${encodeURIComponent(row.id)}` : null,
    extraFileName: row.extra_file_name,
  };
}

function isPaidOrAdminAccount(account: ReconciledAccountState): boolean {
  return (
    account.isAdmin ||
    account.plan === "creator" ||
    account.plan === "pro" ||
    account.plan === "studio"
  );
}

async function handleGetAssetsCatalog(
  request: Request,
  env: WorkerEnv,
  url: URL
): Promise<Response> {
  await ensureCreativeAssetsSchemaAndSeed(env.CREDITS_DB);
  const typeParam = url.searchParams.get("type")?.trim().toLowerCase() ?? "";
  let queryResult: D1Result<CreativeAssetRow>;

  if (typeParam && typeParam !== "all" && ALLOWED_ASSET_TYPES.has(typeParam as CreativeAssetType)) {
    queryResult = await env.CREDITS_DB.prepare(
      `SELECT id, type, name, category, badge, accent_hex, preview_colors_json,
              preview_text, is_pro, version, size_bytes, sha256, bundle_json,
              r2_key, extra_r2_key, extra_file_name, extra_content_type,
              is_active, sort_order, updated_at
       FROM creative_assets
       WHERE is_active = 1 AND type = ?1
       ORDER BY sort_order ASC, id ASC`
    )
      .bind(typeParam)
      .all<CreativeAssetRow>();
  } else {
    queryResult = await env.CREDITS_DB.prepare(
      `SELECT id, type, name, category, badge, accent_hex, preview_colors_json,
              preview_text, is_pro, version, size_bytes, sha256, bundle_json,
              r2_key, extra_r2_key, extra_file_name, extra_content_type,
              is_active, sort_order, updated_at
       FROM creative_assets
       WHERE is_active = 1
       ORDER BY type ASC, sort_order ASC, id ASC`
    ).all<CreativeAssetRow>();
  }

  const rows = queryResult.results ?? [];
  const maxUpdatedAt = rows.reduce((max, r) => (r.updated_at > max ? r.updated_at : max), 0);
  const etag = `W/"assets-${typeParam || "all"}-${rows.length}-${maxUpdatedAt}"`;

  const ifNoneMatch = request.headers.get("If-None-Match")?.trim();
  if (ifNoneMatch && ifNoneMatch === etag) {
    return new Response(null, {
      status: 304,
      headers: {
        ETag: etag,
        "Cache-Control": "public, max-age=120",
      },
    });
  }

  return jsonResponse(
    {
      version: maxUpdatedAt,
      assets: rows.map(serializeCatalogAsset),
    },
    200,
    {
      ETag: etag,
      "Cache-Control": "public, max-age=120",
    }
  );
}

async function authorizeProAssetIfNeeded(
  request: Request,
  env: WorkerEnv,
  row: CreativeAssetRow
): Promise<Response | null> {
  if (row.is_pro !== 1) return null;

  const authHeader = request.headers.get("Authorization") ?? "";
  const match = authHeader.match(/^Bearer\s+(.+)$/i);
  if (!match) {
    return jsonResponse(
      {
        error: "Este recurso é exclusivo para assinantes FPedit PRO.",
        code: "pro_required",
      },
      403
    );
  }

  let userPayload: FirebaseJwtPayload;
  try {
    userPayload = await verifyFirebaseIdToken(match[1].trim(), env.FIREBASE_PROJECT_ID);
  } catch {
    return jsonResponse(
      {
        error: "Sessão inválida. Faça login novamente para usar recursos PRO.",
        code: "pro_required",
      },
      401
    );
  }

  const uid = userPayload.sub!;
  const admin = isAdminUser(userPayload, env);
  const starterCredits = Math.max(0, Number(env.FREE_STARTER_CREDITS ?? "2") || 0);
  const account = await reconcileUserAccount(
    env.CREDITS_DB,
    uid,
    userPayload.email,
    starterCredits,
    admin
  );
  if (!isPaidOrAdminAccount(account)) {
    return jsonResponse(
      {
        error: "Este recurso é exclusivo para assinantes FPedit PRO.",
        code: "pro_required",
      },
      403
    );
  }
  return null;
}

async function handleDownloadAsset(
  request: Request,
  env: WorkerEnv,
  assetId: string
): Promise<Response> {
  await ensureCreativeAssetsSchemaAndSeed(env.CREDITS_DB);
  const row = await env.CREDITS_DB.prepare(
    `SELECT id, type, name, category, badge, accent_hex, preview_colors_json,
            preview_text, is_pro, version, size_bytes, sha256, bundle_json,
            r2_key, extra_r2_key, extra_file_name, extra_content_type,
            is_active, sort_order, updated_at
     FROM creative_assets
     WHERE id = ?1 AND is_active = 1`
  )
    .bind(assetId)
    .first<CreativeAssetRow>();

  if (!row) {
    return jsonResponse({ error: "Asset não encontrado." }, 404);
  }

  const denied = await authorizeProAssetIfNeeded(request, env, row);
  if (denied) return denied;

  const etag = `"asset-${row.id}-v${row.version}"`;
  if (env.ASSETS_BUCKET && row.r2_key) {
    const obj = await env.ASSETS_BUCKET.get(row.r2_key);
    if (obj) {
      return new Response(obj.body, {
        status: 200,
        headers: {
          "Content-Type": obj.httpMetadata?.contentType ?? "application/json; charset=utf-8",
          "Cache-Control": row.is_pro === 1 ? "private, max-age=3600" : "public, max-age=31536000, immutable",
          ETag: etag,
          "X-Content-Type-Options": "nosniff",
        },
      });
    }
  }

  return new Response(row.bundle_json, {
    status: 200,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": row.is_pro === 1 ? "private, max-age=3600" : "public, max-age=31536000, immutable",
      ETag: etag,
      "X-Content-Type-Options": "nosniff",
    },
  });
}

async function handleDownloadAssetFile(
  request: Request,
  env: WorkerEnv,
  assetId: string
): Promise<Response> {
  if (!env.ASSETS_BUCKET) {
    return jsonResponse(
      { error: "Bucket R2 ainda não configurado no Worker.", code: "r2_not_configured" },
      503
    );
  }
  await ensureCreativeAssetsSchemaAndSeed(env.CREDITS_DB);
  const row = await env.CREDITS_DB.prepare(
    `SELECT id, type, name, category, badge, accent_hex, preview_colors_json,
            preview_text, is_pro, version, size_bytes, sha256, bundle_json,
            r2_key, extra_r2_key, extra_file_name, extra_content_type,
            is_active, sort_order, updated_at
     FROM creative_assets
     WHERE id = ?1 AND is_active = 1`
  )
    .bind(assetId)
    .first<CreativeAssetRow>();

  if (!row || !row.extra_r2_key) {
    return jsonResponse({ error: "Arquivo não encontrado." }, 404);
  }

  const denied = await authorizeProAssetIfNeeded(request, env, row);
  if (denied) return denied;

  const obj = await env.ASSETS_BUCKET.get(row.extra_r2_key);
  if (!obj) {
    return jsonResponse({ error: "Arquivo não encontrado no R2." }, 404);
  }

  return new Response(obj.body, {
    status: 200,
    headers: {
      "Content-Type": row.extra_content_type ?? obj.httpMetadata?.contentType ?? "application/octet-stream",
      "Cache-Control": row.is_pro === 1 ? "private, max-age=3600" : "public, max-age=31536000, immutable",
      "X-Content-Type-Options": "nosniff",
    },
  });
}

export default {
  async fetch(
    request: Request,
    env: WorkerEnv,
    ctx: ExecutionContext
  ): Promise<Response> {
    const url = new URL(request.url);

    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: getCorsHeaders(request, env),
      });
    }

    if (request.method === "GET" && url.pathname === "/health") {
      return withCors(
        jsonResponse({ status: "ok", service: "fpedit-gemini-proxy" }, 200),
        request,
        env
      );
    }

    // Rotas públicas da InfinitePay (sem Firebase Auth)
    if (
      request.method === "POST" &&
      url.pathname === "/v1/billing/webhook/infinitepay"
    ) {
      return handleInfinitePayWebhook(request, env);
    }

    if (request.method === "GET" && url.pathname === "/v1/billing/return") {
      return handleBillingReturn(request, env);
    }

    // Rotas públicas (ou com check PRO interno) de assets criativos na nuvem
    if (request.method === "GET" && url.pathname === "/v1/assets/catalog") {
      return withCors(await handleGetAssetsCatalog(request, env, url), request, env);
    }

    const assetDownloadMatch = url.pathname.match(/^\/v1\/assets\/download\/([^/]+)$/);
    if (request.method === "GET" && assetDownloadMatch) {
      const assetId = decodeURIComponent(assetDownloadMatch[1]);
      return withCors(await handleDownloadAsset(request, env, assetId), request, env);
    }

    const assetFileMatch = url.pathname.match(/^\/v1\/assets\/file\/([^/]+)$/);
    if (request.method === "GET" && assetFileMatch) {
      const assetId = decodeURIComponent(assetFileMatch[1]);
      return withCors(await handleDownloadAssetFile(request, env, assetId), request, env);
    }

    const isInteractionsRoute =
      request.method === "POST" && url.pathname === "/v1beta/interactions";
    const isCreditsRoute =
      request.method === "GET" && url.pathname === "/v1/credits";
    const isBillingStatusRoute =
      request.method === "GET" && url.pathname === "/v1/billing/status";
    const isBillingCheckoutRoute =
      request.method === "POST" && url.pathname === "/v1/billing/checkout";
    const isBillingVerifyRoute =
      request.method === "POST" && url.pathname === "/v1/billing/verify";
    const isAdminUpsertAssetRoute =
      request.method === "POST" && url.pathname === "/v1/admin/assets";
    const adminUploadMatch = url.pathname.match(/^\/v1\/admin\/assets\/([^/]+)\/file$/);
    const isAdminUploadAssetFileRoute =
      request.method === "PUT" && adminUploadMatch !== null;

    if (
      !isInteractionsRoute &&
      !isCreditsRoute &&
      !isBillingStatusRoute &&
      !isBillingCheckoutRoute &&
      !isBillingVerifyRoute &&
      !isAdminUpsertAssetRoute &&
      !isAdminUploadAssetFileRoute
    ) {
      return withCors(jsonResponse({ error: "Not found" }, 404), request, env);
    }

    if (isInteractionsRoute && !env.GEMINI_API_KEY) {
      console.error(
        JSON.stringify({ event: "config_error", reason: "missing_gemini_api_key" })
      );
      return withCors(
        jsonResponse({ error: "Server configuration error: missing API key" }, 500),
        request,
        env
      );
    }

    // 1. Verificar Firebase Auth ID Token
    const authHeader = request.headers.get("Authorization") ?? "";
    const match = authHeader.match(/^Bearer\s+(.+)$/i);
    if (!match) {
      return withCors(
        jsonResponse({ error: "Missing Authorization Bearer token" }, 401),
        request,
        env
      );
    }

    let userPayload: FirebaseJwtPayload;
    try {
      userPayload = await verifyFirebaseIdToken(
        match[1].trim(),
        env.FIREBASE_PROJECT_ID
      );
    } catch (err) {
      const reason = err instanceof Error ? err.message : "Unauthorized";
      console.warn(JSON.stringify({ event: "auth_failed", reason }));
      return jsonResponse({ error: `Unauthorized: ${reason}` }, 401);
    }

    const uid = userPayload.sub!;
    const admin = isAdminUser(userPayload, env);
    const starterCredits = Math.max(0, Number(env.FREE_STARTER_CREDITS ?? "2") || 0);

    // 2. Verificar Firebase App Check (Play Integrity)
    const appCheckToken = request.headers.get("X-Firebase-AppCheck")?.trim();
    const enforceAppCheck = String(env.ENFORCE_APP_CHECK).toLowerCase() === "true";
    let appCheckVerified = false;

    if (appCheckToken) {
      try {
        await verifyFirebaseAppCheckToken(
          appCheckToken,
          env.FIREBASE_PROJECT_NUMBER,
          env.FIREBASE_ANDROID_APP_ID
        );
        appCheckVerified = true;
      } catch (err) {
        const reason = err instanceof Error ? err.message : "Invalid App Check token";
        console.warn(JSON.stringify({ event: "app_check_failed", uid, reason }));
        return jsonResponse({ error: `Unauthorized App Check: ${reason}` }, 401);
      }
    } else if (enforceAppCheck) {
      console.warn(JSON.stringify({ event: "app_check_missing_blocked", uid }));
      return jsonResponse(
        { error: "App Check verification required. Update FPedit from Google Play." },
        401
      );
    }

    // Endpoint para consulta de saldo de créditos
    if (isCreditsRoute) {
      const account = await reconcileUserAccount(
        env.CREDITS_DB,
        uid,
        userPayload.email,
        starterCredits,
        admin
      );
      const checkoutConfigured = normalizeInfinitePayHandle(env).length > 0;
      return jsonResponse(
        {
          uid: account.uid,
          plan: account.plan,
          creditsBalance: account.creditsBalance,
          monthlyQuota: account.monthlyQuota,
          isAdmin: account.isAdmin,
          billingCycle: account.billingCycle,
          subscriptionStatus: account.subscriptionStatus,
          expiresAt: account.expiresAt,
          checkoutConfigured,
        },
        200
      );
    }

    // Endpoint de catálogo, assinatura atual e histórico de pedidos
    if (isBillingStatusRoute) {
      const account = await reconcileUserAccount(
        env.CREDITS_DB,
        uid,
        userPayload.email,
        starterCredits,
        admin
      );
      const catalog = buildBillingCatalog(env);
      const ordersQuery = await env.CREDITS_DB.prepare(
        `SELECT order_nsu, uid, email, plan_id, billing_cycle, amount_cents,
                credits_to_grant, duration_days, status, checkout_url,
                invoice_slug, transaction_nsu, capture_method, paid_amount_cents,
                receipt_url, created_at, paid_at, updated_at
         FROM billing_orders
         WHERE uid = ?1
         ORDER BY created_at DESC
         LIMIT 10`
      )
        .bind(uid)
        .all<BillingOrderRow>();

      const recentOrders = (ordersQuery.results ?? []).map(serializeBillingOrder);
      const checkoutConfigured = normalizeInfinitePayHandle(env).length > 0;

      return jsonResponse(
        {
          account,
          checkoutConfigured,
          annualDiscountPercent: catalog.annualDiscountPercent,
          plans: catalog.plans,
          creditPacks: catalog.creditPacks,
          recentOrders,
        },
        200
      );
    }

    // Endpoint para gerar link de checkout InfinitePay
    if (isBillingCheckoutRoute) {
      const checkoutLimit = await checkAndIncrementRateLimit(
        env.CREDITS_DB,
        `uid_checkout:${uid}`,
        UID_CHECKOUT_MAX_REQUESTS_PER_WINDOW,
        RATE_LIMIT_WINDOW_SEC
      );
      if (!checkoutLimit.allowed) {
        return jsonResponse(
          {
            error: "Muitas tentativas de checkout seguidas. Aguarde alguns minutos.",
            code: "rate_limited",
          },
          429,
          { "Retry-After": String(checkoutLimit.retryAfterSec) }
        );
      }

      const bodyRead = await readBoundedText(request, 16 * 1024);
      if (bodyRead.tooLarge) {
        return jsonResponse({ error: "Payload de checkout muito grande." }, 413);
      }

      let rawBody: Record<string, unknown>;
      try {
        const parsed: unknown = JSON.parse(bodyRead.text ?? "");
        if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
          return jsonResponse({ error: "Corpo JSON inválido." }, 400);
        }
        rawBody = parsed as Record<string, unknown>;
      } catch {
        return jsonResponse({ error: "Corpo JSON inválido." }, 400);
      }

      const itemId =
        typeof rawBody.itemId === "string" ? rawBody.itemId.trim().toLowerCase() : "";
      const requestedCycle =
        typeof rawBody.billingCycle === "string"
          ? rawBody.billingCycle.trim().toLowerCase()
          : "monthly";
      const customerName =
        typeof rawBody.customerName === "string"
          ? rawBody.customerName.trim().slice(0, 120)
          : undefined;

      const catalog = buildBillingCatalog(env);
      const selectedPlan = catalog.plans.find((p) => p.id === itemId);
      const selectedPack = catalog.creditPacks.find((p) => p.id === itemId);

      if (!selectedPlan && !selectedPack) {
        return jsonResponse({ error: "Plano ou pacote de créditos inválido." }, 400);
      }

      let planId = "";
      let billingCycle = "monthly";
      let amountCents = 0;
      let creditsToGrant = 0;
      let durationDays = 0;
      let description = "";

      if (selectedPlan) {
        if (requestedCycle !== "monthly" && requestedCycle !== "annual") {
          return jsonResponse(
            { error: "Ciclo de cobrança inválido (use monthly ou annual)." },
            400
          );
        }
        planId = selectedPlan.id;
        billingCycle = requestedCycle;
        if (requestedCycle === "annual") {
          amountCents = selectedPlan.annualPriceCents;
          creditsToGrant = selectedPlan.annualTotalCredits;
          durationDays = 365;
          description = `FPedit ${selectedPlan.name} Anual (${creditsToGrant} créditos IA)`;
        } else {
          amountCents = selectedPlan.monthlyPriceCents;
          creditsToGrant = selectedPlan.monthlyCredits;
          durationDays = 30;
          description = `FPedit ${selectedPlan.name} Mensal (${creditsToGrant} créditos IA)`;
        }
      } else if (selectedPack) {
        planId = selectedPack.id;
        billingCycle = "one_time";
        amountCents = selectedPack.priceCents;
        creditsToGrant = selectedPack.credits;
        durationDays = 0;
        description = `FPedit Recarga ${selectedPack.name}`;
      }

      if (normalizeInfinitePayHandle(env).length === 0) {
        return jsonResponse(
          {
            error:
              "Checkout InfinitePay aguardando configuração da InfiniteTag/API no servidor.",
            code: "infinitepay_not_configured",
          },
          503
        );
      }

      await ensureBillingTables(env.CREDITS_DB);
      const orderNsu = `fpe_${crypto.randomUUID().replace(/-/g, "").slice(0, 20)}`;
      const nowMs = Date.now();

      await env.CREDITS_DB.prepare(
        `INSERT INTO billing_orders (
           order_nsu, uid, email, plan_id, billing_cycle, amount_cents,
           credits_to_grant, duration_days, status, created_at, updated_at
         )
         VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, 'pending', ?9, ?9)`
      )
        .bind(
          orderNsu,
          uid,
          userPayload.email ?? null,
          planId,
          billingCycle,
          amountCents,
          creditsToGrant,
          durationDays,
          nowMs
        )
        .run();

      const redirectUrl = `${url.origin}/v1/billing/return`;
      const webhookSecret = (env.INFINITEPAY_WEBHOOK_SECRET ?? "").trim();
      const webhookUrl =
        webhookSecret.length > 0
          ? `${url.origin}/v1/billing/webhook/infinitepay?token=${encodeURIComponent(webhookSecret)}`
          : `${url.origin}/v1/billing/webhook/infinitepay`;

      const linkResult = await createInfinitePayCheckoutLink(env, {
        orderNsu,
        description,
        amountCents,
        redirectUrl,
        webhookUrl,
        customerName,
        customerEmail: userPayload.email,
      });

      if (!linkResult.ok) {
        await env.CREDITS_DB.prepare(
          `UPDATE billing_orders SET status = 'failed', updated_at = ?1 WHERE order_nsu = ?2`
        )
          .bind(Date.now(), orderNsu)
          .run();

        console.error(
          JSON.stringify({
            event: "infinitepay_checkout_link_failed",
            uid,
            orderNsu,
            status: linkResult.status,
            error: linkResult.error,
          })
        );
        return jsonResponse(
          { error: linkResult.error, code: "infinitepay_checkout_error" },
          linkResult.status >= 400 && linkResult.status < 600
            ? linkResult.status
            : 502
        );
      }

      await env.CREDITS_DB.prepare(
        `UPDATE billing_orders SET checkout_url = ?1, updated_at = ?2 WHERE order_nsu = ?3`
      )
        .bind(linkResult.checkoutUrl, Date.now(), orderNsu)
        .run();

      console.log(
        JSON.stringify({
          event: "billing_checkout_created",
          uid,
          orderNsu,
          planId,
          billingCycle,
          amountCents,
        })
      );

      return jsonResponse(
        {
          orderNsu,
          checkoutUrl: linkResult.checkoutUrl,
          itemId: planId,
          billingCycle,
          amountCents,
          creditsToGrant,
          description,
        },
        200
      );
    }

    // Endpoint para verificar e ativar um pedido após retorno do checkout
    if (isBillingVerifyRoute) {
      const bodyRead = await readBoundedText(request, 16 * 1024);
      if (bodyRead.tooLarge) {
        return jsonResponse({ error: "Payload muito grande." }, 413);
      }

      let rawBody: Record<string, unknown>;
      try {
        const parsed: unknown = JSON.parse(bodyRead.text ?? "");
        if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
          return jsonResponse({ error: "Corpo JSON inválido." }, 400);
        }
        rawBody = parsed as Record<string, unknown>;
      } catch {
        return jsonResponse({ error: "Corpo JSON inválido." }, 400);
      }

      const orderNsu =
        typeof rawBody.orderNsu === "string" ? rawBody.orderNsu.trim() : "";
      if (!orderNsu) {
        return jsonResponse({ error: "orderNsu é obrigatório." }, 400);
      }

      await ensureBillingTables(env.CREDITS_DB);
      let order = await env.CREDITS_DB.prepare(
        `SELECT order_nsu, uid, email, plan_id, billing_cycle, amount_cents,
                credits_to_grant, duration_days, status, checkout_url,
                invoice_slug, transaction_nsu, capture_method, paid_amount_cents,
                receipt_url, created_at, paid_at, updated_at
         FROM billing_orders
         WHERE order_nsu = ?1 AND uid = ?2`
      )
        .bind(orderNsu, uid)
        .first<BillingOrderRow>();

      if (!order) {
        return jsonResponse({ error: "Pedido não encontrado." }, 404);
      }

      const slugInput =
        typeof rawBody.slug === "string" && rawBody.slug.trim()
          ? rawBody.slug.trim()
          : order.invoice_slug;
      const transactionNsuInput =
        typeof rawBody.transactionNsu === "string" && rawBody.transactionNsu.trim()
          ? rawBody.transactionNsu.trim()
          : order.transaction_nsu;

      if (slugInput !== order.invoice_slug || transactionNsuInput !== order.transaction_nsu) {
        await persistOrderMetadata(env.CREDITS_DB, orderNsu, {
          invoiceSlug: slugInput,
          transactionNsu: transactionNsuInput,
        });
      }

      if (
        order.status !== "paid" &&
        normalizeInfinitePayHandle(env).length > 0 &&
        (slugInput || transactionNsuInput)
      ) {
        const check = await verifyInfinitePayPayment(env, {
          orderNsu,
          slug: slugInput,
          transactionNsu: transactionNsuInput,
        });

        const amountValid =
          check.paidAmount === null || check.paidAmount >= order.amount_cents;

        if (check.ok && check.paid && amountValid) {
          const fulfilled = await fulfillBillingOrderAtomically(
            env.CREDITS_DB,
            orderNsu,
            {
              invoiceSlug: slugInput,
              transactionNsu: transactionNsuInput,
              captureMethod: check.captureMethod,
              paidAmountCents: check.paidAmount,
              receiptUrl: check.receiptUrl,
            }
          );
          if (fulfilled.order) {
            order = fulfilled.order;
          }
        }
      }

      const account = await reconcileUserAccount(
        env.CREDITS_DB,
        uid,
        userPayload.email,
        starterCredits,
        admin
      );

      const isPaid = order.status === "paid";
      return jsonResponse(
        {
          orderNsu: order.order_nsu,
          status: order.status,
          paid: isPaid,
          planId: order.plan_id,
          billingCycle: order.billing_cycle,
          creditsGranted: isPaid ? order.credits_to_grant : 0,
          receiptUrl: sanitizeInfinitePayReceiptUrl(order.receipt_url),
          account,
        },
        200
      );
    }

    // Admin: criar ou atualizar asset criativo no catálogo D1 (e opcionalmente no R2)
    if (isAdminUpsertAssetRoute) {
      if (!admin) {
        return withCors(
          jsonResponse({ error: "Acesso restrito a administradores." }, 403),
          request,
          env
        );
      }

      const bodyRead = await readBoundedText(request, 256 * 1024);
      if (bodyRead.tooLarge) {
        return withCors(
          jsonResponse({ error: "Payload de asset excede 256 KB." }, 413),
          request,
          env
        );
      }

      let rawBody: Record<string, unknown>;
      try {
        const parsed: unknown = JSON.parse(bodyRead.text ?? "");
        if (!parsed || typeof parsed !== "object" || Array.isArray(parsed)) {
          return withCors(jsonResponse({ error: "Corpo JSON inválido." }, 400), request, env);
        }
        rawBody = parsed as Record<string, unknown>;
      } catch {
        return withCors(jsonResponse({ error: "Corpo JSON inválido." }, 400), request, env);
      }

      const id = typeof rawBody.id === "string" ? rawBody.id.trim() : "";
      const type = typeof rawBody.type === "string" ? rawBody.type.trim().toLowerCase() : "";
      const name = typeof rawBody.name === "string" ? rawBody.name.trim() : "";
      const category = typeof rawBody.category === "string" ? rawBody.category.trim() : "geral";
      const badge =
        typeof rawBody.badge === "string" && rawBody.badge.trim()
          ? rawBody.badge.trim().slice(0, 24)
          : null;
      const accentHex =
        typeof rawBody.accentHex === "string" && rawBody.accentHex.trim()
          ? rawBody.accentHex.trim()
          : "#00D8F5";
      const previewText =
        typeof rawBody.previewText === "string" && rawBody.previewText.trim()
          ? rawBody.previewText.trim().slice(0, 32)
          : null;
      const previewColors = Array.isArray(rawBody.previewColors)
        ? rawBody.previewColors.filter((c): c is string => typeof c === "string")
        : [accentHex];
      const isPro = rawBody.isPro === true ? 1 : 0;
      const isActive = rawBody.isActive === false ? 0 : 1;
      const version =
        typeof rawBody.version === "number" && Number.isFinite(rawBody.version) && rawBody.version >= 1
          ? Math.round(rawBody.version)
          : 1;
      const sortOrder =
        typeof rawBody.sortOrder === "number" && Number.isFinite(rawBody.sortOrder)
          ? Math.round(rawBody.sortOrder)
          : 100;
      const bundle =
        rawBody.bundle && typeof rawBody.bundle === "object" && !Array.isArray(rawBody.bundle)
          ? (rawBody.bundle as Record<string, unknown>)
          : null;

      if (!id || !/^[a-z0-9_.-]{3,64}$/i.test(id)) {
        return withCors(jsonResponse({ error: "ID de asset inválido." }, 400), request, env);
      }
      if (!ALLOWED_ASSET_TYPES.has(type as CreativeAssetType)) {
        return withCors(jsonResponse({ error: "Tipo de asset inválido." }, 400), request, env);
      }
      if (!name || !bundle) {
        return withCors(
          jsonResponse({ error: "Campos name e bundle são obrigatórios." }, 400),
          request,
          env
        );
      }

      await ensureCreativeAssetsSchemaAndSeed(env.CREDITS_DB);
      const bundleJson = JSON.stringify(bundle);
      const bundleBytes = new TextEncoder().encode(bundleJson);
      const r2Key = env.ASSETS_BUCKET ? `assets/${type}/${id}/v${version}/bundle.json` : null;
      if (env.ASSETS_BUCKET && r2Key) {
        await env.ASSETS_BUCKET.put(r2Key, bundleBytes, {
          httpMetadata: { contentType: "application/json; charset=utf-8" },
        });
      }

      const nowMs = Date.now();
      await env.CREDITS_DB.prepare(
        `INSERT INTO creative_assets (
           id, type, name, category, badge, accent_hex, preview_colors_json,
           preview_text, is_pro, version, size_bytes, bundle_json, r2_key,
           is_active, sort_order, updated_at
         ) VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?10, ?11, ?12, ?13, ?14, ?15, ?16)
         ON CONFLICT(id) DO UPDATE SET
           type = excluded.type,
           name = excluded.name,
           category = excluded.category,
           badge = excluded.badge,
           accent_hex = excluded.accent_hex,
           preview_colors_json = excluded.preview_colors_json,
           preview_text = excluded.preview_text,
           is_pro = excluded.is_pro,
           version = excluded.version,
           size_bytes = excluded.size_bytes,
           bundle_json = excluded.bundle_json,
           r2_key = COALESCE(excluded.r2_key, creative_assets.r2_key),
           is_active = excluded.is_active,
           sort_order = excluded.sort_order,
           updated_at = excluded.updated_at`
      )
        .bind(
          id,
          type,
          name,
          category,
          badge,
          accentHex,
          JSON.stringify(previewColors),
          previewText,
          isPro,
          version,
          bundleBytes.byteLength,
          bundleJson,
          r2Key,
          isActive,
          sortOrder,
          nowMs
        )
        .run();

      return withCors(
        jsonResponse({ ok: true, id, version, r2Stored: r2Key !== null }, 200),
        request,
        env
      );
    }

    // Admin: upload de arquivo binário (WebP, PNG, TTF, OTF) direto para o R2
    if (isAdminUploadAssetFileRoute && adminUploadMatch) {
      if (!admin) {
        return withCors(
          jsonResponse({ error: "Acesso restrito a administradores." }, 403),
          request,
          env
        );
      }
      if (!env.ASSETS_BUCKET) {
        return withCors(
          jsonResponse(
            { error: "Bucket R2 (ASSETS_BUCKET) ainda não configurado.", code: "r2_not_configured" },
            503
          ),
          request,
          env
        );
      }
      const assetId = decodeURIComponent(adminUploadMatch[1]);
      await ensureCreativeAssetsSchemaAndSeed(env.CREDITS_DB);
      const row = await env.CREDITS_DB.prepare(
        `SELECT id, type, version FROM creative_assets WHERE id = ?1`
      )
        .bind(assetId)
        .first<{ id: string; type: CreativeAssetType; version: number }>();

      if (!row) {
        return withCors(jsonResponse({ error: "Asset não encontrado." }, 404), request, env);
      }

      const contentType = request.headers.get("Content-Type") ?? "application/octet-stream";
      const fileName =
        url.searchParams.get("name")?.trim().replace(/[^A-Za-z0-9_.-]/g, "_") || "asset.bin";
      const bytes = await request.arrayBuffer();
      if (bytes.byteLength === 0 || bytes.byteLength > 8 * 1024 * 1024) {
        return withCors(
          jsonResponse({ error: "Tamanho do arquivo inválido (máx. 8 MB)." }, 400),
          request,
          env
        );
      }

      const extraR2Key = `assets/${row.type}/${row.id}/v${row.version}/${fileName}`;
      await env.ASSETS_BUCKET.put(extraR2Key, bytes, {
        httpMetadata: { contentType },
      });

      await env.CREDITS_DB.prepare(
        `UPDATE creative_assets
         SET extra_r2_key = ?1,
             extra_file_name = ?2,
             extra_content_type = ?3,
             size_bytes = size_bytes + ?4,
             updated_at = ?5
         WHERE id = ?6`
      )
        .bind(extraR2Key, fileName, contentType, bytes.byteLength, Date.now(), row.id)
        .run();

      return withCors(
        jsonResponse(
          {
            ok: true,
            id: row.id,
            extraFileUrl: `/v1/assets/file/${encodeURIComponent(row.id)}`,
            extraFileName: fileName,
          },
          200
        ),
        request,
        env
      );
    }

    // 3. Rate limiting por IP na borda D1 (proteção contra rodízio de contas)
    const clientIp = request.headers.get("CF-Connecting-IP") ?? "unknown";
    const ipLimit = await checkAndIncrementRateLimit(
      env.CREDITS_DB,
      `ip:${clientIp}`,
      IP_MAX_REQUESTS_PER_WINDOW,
      RATE_LIMIT_WINDOW_SEC
    );
    if (!ipLimit.allowed) {
      console.warn(JSON.stringify({ event: "rate_limit_ip", uid, clientIp }));
      return jsonResponse(
        {
          error: "Muitas requisições vindas desta rede. Aguarde alguns minutos.",
          code: "rate_limited",
        },
        429,
        { "Retry-After": String(ipLimit.retryAfterSec) }
      );
    }

    // 4. Ler e limitar tamanho do corpo (máx. 10 MB)
    const bodyRead = await readBoundedText(request, MAX_BODY_BYTES);
    if (bodyRead.tooLarge) {
      return jsonResponse(
        { error: "Arquivo ou requisição muito grande (máximo 10 MB)." },
        413
      );
    }

    let parsedJson: unknown;
    try {
      parsedJson = JSON.parse(bodyRead.text ?? "");
    } catch {
      return jsonResponse({ error: "Invalid JSON request body" }, 400);
    }

    // 5. Validar estritamente modelo, resoluções, durações e reconstruir JSON limpo
    const validation = validateAndSanitizeRequest(parsedJson);
    if (!validation.ok) {
      console.warn(
        JSON.stringify({
          event: "payload_rejected",
          uid,
          status: validation.error.status,
          reason: validation.error.message,
        })
      );
      return jsonResponse({ error: validation.error.message }, validation.error.status);
    }

    const { sanitized, category, creditCost } = validation.value;

    // 6. Rate limiting por UID (separado entre mídia e texto)
    const uidBucket = category === "text" ? `uid_text:${uid}` : `uid_media:${uid}`;
    const uidMax =
      category === "text"
        ? UID_TEXT_MAX_REQUESTS_PER_WINDOW
        : UID_MEDIA_MAX_REQUESTS_PER_WINDOW;
    const uidLimit = await checkAndIncrementRateLimit(
      env.CREDITS_DB,
      uidBucket,
      uidMax,
      RATE_LIMIT_WINDOW_SEC
    );
    if (!uidLimit.allowed) {
      console.warn(JSON.stringify({ event: "rate_limit_uid", uid, category }));
      return jsonResponse(
        {
          error: "Você atingiu o limite temporário de gerações. Tente novamente em alguns minutos.",
          code: "rate_limited",
        },
        429,
        { "Retry-After": String(uidLimit.retryAfterSec) }
      );
    }

    // 7. Controle atômico de créditos por usuário (D1 SQLite)
    const reconciledAccount = await reconcileUserAccount(
      env.CREDITS_DB,
      uid,
      userPayload.email,
      starterCredits,
      admin
    );
    const bypassDebit =
      admin || reconciledAccount.plan === "admin" || creditCost === 0;
    let remainingCredits = reconciledAccount.creditsBalance;

    if (!bypassDebit) {
      const debit = await debitUserCredits(env.CREDITS_DB, uid, creditCost);
      remainingCredits = debit.remaining;
      if (!debit.debited) {
        console.warn(
          JSON.stringify({
            event: "insufficient_credits",
            uid,
            model: sanitized.model,
            required: creditCost,
            remaining: remainingCredits,
          })
        );
        return jsonResponse(
          {
            error: `Créditos insuficientes. Esta ação custa ${creditCost} crédito(s) e você tem ${remainingCredits}.`,
            code: "insufficient_credits",
            requiredCredits: creditCost,
            remainingCredits,
          },
          402
        );
      }
    }

    // 8. Encaminhar payload sanitizado ao Gemini e fazer streaming da resposta
    const startedAt = Date.now();
    let upstreamResponse: Response;
    try {
      upstreamResponse = await fetch(GEMINI_INTERACTIONS_URL, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          "x-goog-api-key": env.GEMINI_API_KEY,
        },
        body: JSON.stringify(sanitized),
      });
    } catch (err) {
      if (!bypassDebit) {
        await refundUserCredits(env.CREDITS_DB, uid, creditCost);
        ctx.waitUntil(
          recordUsageLedger(env.CREDITS_DB, uid, sanitized.model, creditCost, "refunded_network_error")
        );
      }
      console.error(
        JSON.stringify({
          event: "upstream_network_error",
          uid,
          model: sanitized.model,
          error: err instanceof Error ? err.message : String(err),
        })
      );
      return jsonResponse({ error: "Erro de comunicação com o servidor de IA." }, 502);
    }

    if (!upstreamResponse.ok && !bypassDebit) {
      await refundUserCredits(env.CREDITS_DB, uid, creditCost);
      remainingCredits += creditCost;
      ctx.waitUntil(
        recordUsageLedger(
          env.CREDITS_DB,
          uid,
          sanitized.model,
          creditCost,
          `refunded_http_${upstreamResponse.status}`
        )
      );
    } else if (upstreamResponse.ok) {
      ctx.waitUntil(
        recordUsageLedger(
          env.CREDITS_DB,
          uid,
          sanitized.model,
          bypassDebit ? 0 : creditCost,
          "completed"
        )
      );
    }

    console.log(
      JSON.stringify({
        event: "gemini_interaction_proxied",
        uid,
        model: sanitized.model,
        category,
        creditCost: bypassDebit ? 0 : creditCost,
        remainingCredits,
        appCheckVerified,
        status: upstreamResponse.status,
        durationMs: Date.now() - startedAt,
      })
    );

    const responseHeaders = new Headers();
    const contentType = upstreamResponse.headers.get("Content-Type");
    if (contentType) {
      responseHeaders.set("Content-Type", contentType);
    }
    responseHeaders.set("Cache-Control", "no-store");
    responseHeaders.set("X-Content-Type-Options", "nosniff");
    responseHeaders.set("X-Credits-Cost", String(bypassDebit ? 0 : creditCost));
    responseHeaders.set("X-Credits-Remaining", String(remainingCredits));

    return new Response(upstreamResponse.body, {
      status: upstreamResponse.status,
      headers: responseHeaders,
    });
  },
} satisfies ExportedHandler<WorkerEnv>;
