// MXW01 Print Pro - Professional Sticker Templates
import type { Template } from '@/types';

const createTemplate = (
  id: string,
  name: string,
  description: string,
  category: string,
  emoji: string,
  defaultMessage: string = 'Mesajını Yaz!'
): Template => ({
  id,
  name,
  description,
  jobs: [
    {
      id: 'txt1',
      type: 'text',
      name: 'Emoji',
      content: {
        text: emoji,
        fontSize: 80,
        bold: false,
        align: 'center',
        marginTop: 15,
        marginBottom: 5,
      },
      createdAt: Date.now(),
      updatedAt: Date.now(),
      order: 0,
    },
    {
      id: 'txt2',
      type: 'text',
      name: 'Mesaj',
      content: {
        text: '{{message}}',
        fontSize: 24,
        bold: true,
        align: 'center',
        marginTop: 5,
        marginBottom: 15,
      },
      createdAt: Date.now(),
      updatedAt: Date.now(),
      order: 1,
    },
  ],
  variables: [
    {
      name: 'message',
      label: 'Mesajın',
      type: 'text',
      defaultValue: defaultMessage,
      required: false,
    },
  ],
  category,
  createdAt: Date.now(),
  updatedAt: Date.now(),
  isDefault: true,
});

export const DEFAULT_TEMPLATES: Template[] = [
  // KAWAII FOOD
  createTemplate('kawaii-donut', '🍩 Tatlı Donut', 'Sevimli donut çıkartması', 'Kawaii', '🍩', 'Tatlı Günler!'),
  createTemplate('kawaii-burger', '🍔 Mutlu Burger', 'Gülen hamburger', 'Kawaii', '🍔', 'Afiyet Olsun!'),
  createTemplate('kawaii-pizza', '🍕 Pizza Dilimi', 'Pizza çıkartması', 'Kawaii', '🍕', 'Pizza Zamanı!'),
  createTemplate('kawaii-coffee', '☕ Kahve Fincanı', 'Kahve molası', 'Kawaii', '☕', 'Kahve Molası!'),
  createTemplate('kawaii-icecream', '🍦 Dondurma', 'Tatlı dondurma', 'Kawaii', '🍦', 'Serinle!'),
  createTemplate('kawaii-cake', '🍰 Pasta Dilimi', 'Tatlı pasta', 'Kawaii', '🍰', 'Tatlı Anlar!'),
  createTemplate('kawaii-cookie', '🍪 Kurabiye', 'Çıtır kurabiye', 'Kawaii', '🍪', 'Afiyetle!'),
  
  // CUTE ANIMALS
  createTemplate('animal-cat', '🐱 Sevimli Kedi', 'Kawaii kedi', 'Hayvanlar', '🐱', 'Miyav!'),
  createTemplate('animal-dog', '🐶 Tatlı Köpek', 'Sevimli köpek', 'Hayvanlar', '🐶', 'Hav Hav!'),
  createTemplate('animal-bear', '🐻 Tatlı Ayı', 'Sevimli ayı', 'Hayvanlar', '🐻', 'Kocaman Sarılma!'),
  createTemplate('animal-rabbit', '🐰 Sevimli Tavşan', 'Kawaii tavşan', 'Hayvanlar', '🐰', 'Hop Hop!'),
  createTemplate('animal-unicorn', '🦄 Sihirli Unicorn', 'Unicorn çıkartması', 'Hayvanlar', '🦄', 'Sihirli Anlar!'),
  createTemplate('animal-panda', '🐼 Panda', 'Sevimli panda', 'Hayvanlar', '🐼', 'Bambu Zamanı!'),
  
  // EMOJI & EMOTIONS
  createTemplate('emoji-heart', '❤️ Aşk Kalbi', 'Sevgi dolu kalp', 'Emoji', '❤️', 'Seni Seviyorum!'),
  createTemplate('emoji-star', '⭐ Parlayan Yıldız', 'Motivasyon yıldızı', 'Emoji', '⭐', 'Başarabilirsin!'),
  createTemplate('emoji-rainbow', '🌈 Gökkuşağı', 'Renkli gökkuşağı', 'Emoji', '🌈', 'Mutlu Günler!'),
  createTemplate('emoji-cloud', '☁️ Bulut', 'Sevimli bulut', 'Emoji', '☁️', 'Hayaller!'),
  createTemplate('emoji-flower', '🌸 Çiçek', 'Güzel çiçek', 'Emoji', '🌸', 'Bahar Geldi!'),
  createTemplate('emoji-gift', '🎁 Hediye', 'Sürpriz hediye', 'Emoji', '🎁', 'Sana Hediye!'),
  
  // CELEBRATION
  {
    id: 'celebration-party',
    name: '🎉 Kutlama',
    description: 'Kutlama mesajı - 2 satır',
    jobs: [
      {
        id: 'txt1',
        type: 'text',
        name: 'Başlık',
        content: {
          text: '🎉 {{title}} 🎉',
          fontSize: 28,
          bold: true,
          align: 'center',
          marginTop: 15,
          marginBottom: 5,
        },
        createdAt: Date.now(),
        updatedAt: Date.now(),
        order: 0,
      },
      {
        id: 'txt2',
        type: 'text',
        name: 'Mesaj',
        content: {
          text: '{{message}}',
          fontSize: 22,
          align: 'center',
          marginTop: 5,
          marginBottom: 15,
        },
        createdAt: Date.now(),
        updatedAt: Date.now(),
        order: 1,
      },
    ],
    variables: [
      { name: 'title', label: 'Kutlama Başlığı', type: 'text', defaultValue: 'Tebrikler!', required: true },
      { name: 'message', label: 'Kutlama Mesajı', type: 'text', defaultValue: 'Harika iş!', required: false },
    ],
    category: 'Kutlama',
    createdAt: Date.now(),
    updatedAt: Date.now(),
    isDefault: true,
  },
  {
    id: 'celebration-birthday',
    name: '🎂 Doğum Günü',
    description: 'Doğum günü kutlaması',
    jobs: [
      {
        id: 'txt1',
        type: 'text',
        name: 'İsim',
        content: {
          text: '🎂 {{name}} 🎂',
          fontSize: 30,
          bold: true,
          align: 'center',
          marginTop: 15,
          marginBottom: 5,
        },
        createdAt: Date.now(),
        updatedAt: Date.now(),
        order: 0,
      },
      {
        id: 'txt2',
        type: 'text',
        name: 'Dilek',
        content: {
          text: 'Doğum Günün Kutlu Olsun!',
          fontSize: 22,
          align: 'center',
          marginTop: 5,
          marginBottom: 15,
        },
        createdAt: Date.now(),
        updatedAt: Date.now(),
        order: 1,
      },
    ],
    variables: [{ name: 'name', label: 'İsim', type: 'text', defaultValue: 'Ahmet', required: true }],
    category: 'Kutlama',
    createdAt: Date.now(),
    updatedAt: Date.now(),
    isDefault: true,
  },
  
  // THANK YOU
  {
    id: 'thankyou-box',
    name: '💝 Teşekkür',
    description: 'Teşekkür kutusu',
    jobs: [
      {
        id: 'box',
        type: 'box',
        name: 'Kutu',
        content: {
          text: '💝 Teşekkür Ederim {{name}} 💝',
          fontSize: 22,
          bold: true,
          align: 'center',
          padding: 15,
          boxStyle: 'rounded',
          marginTop: 10,
          marginBottom: 10,
        },
        createdAt: Date.now(),
        updatedAt: Date.now(),
        order: 0,
      },
    ],
    variables: [{ name: 'name', label: 'Kime?', type: 'text', defaultValue: '', required: false }],
    category: 'Teşekkür',
    createdAt: Date.now(),
    updatedAt: Date.now(),
    isDefault: true,
  },
  {
    id: 'thankyou-flowers',
    name: '🌸 Çiçekli Teşekkür',
    description: 'Çiçek emojili teşekkür',
    jobs: [
      {
        id: 'txt',
        type: 'text',
        name: 'Mesaj',
        content: {
          text: '🌸 {{message}} 🌸',
          fontSize: 24,
          bold: true,
          align: 'center',
          marginTop: 12,
          marginBottom: 12,
        },
        createdAt: Date.now(),
        updatedAt: Date.now(),
        order: 0,
      },
    ],
    variables: [{ name: 'message', label: 'Teşekkür Mesajın', type: 'text', defaultValue: 'Çok Teşekkürler!', required: true }],
    category: 'Teşekkür',
    createdAt: Date.now(),
    updatedAt: Date.now(),
    isDefault: true,
  },
  
  // REMINDER
  {
    id: 'reminder-note',
    name: '📝 Hatırlatma',
    description: 'Hatırlatma notu',
    jobs: [
      {
        id: 'box',
        type: 'box',
        name: 'Not',
        content: {
          text: '📝 HATIRLATMA\n\n{{message}}',
          fontSize: 20,
          bold: true,
          align: 'left',
          padding: 12,
          boxStyle: 'single',
          marginTop: 10,
          marginBottom: 10,
        },
        createdAt: Date.now(),
        updatedAt: Date.now(),
        order: 0,
      },
    ],
    variables: [{ name: 'message', label: 'Hatırlatma', type: 'text', defaultValue: 'Yapılacaklar...', required: true }],
    category: 'Hatırlatma',
    createdAt: Date.now(),
    updatedAt: Date.now(),
    isDefault: true,
  },
  {
    id: 'reminder-alarm',
    name: '⏰ Önemli Hatırlatma',
    description: 'Acil hatırlatma',
    jobs: [
      {
        id: 'txt',
        type: 'text',
        name: 'Mesaj',
        content: {
          text: '⏰ ÖNEMLİ ⏰\n{{message}}',
          fontSize: 24,
          bold: true,
          align: 'center',
          marginTop: 12,
          marginBottom: 12,
        },
        createdAt: Date.now(),
        updatedAt: Date.now(),
        order: 0,
      },
    ],
    variables: [{ name: 'message', label: 'Önemli Mesaj', type: 'text', defaultValue: 'Unutma!', required: true }],
    category: 'Hatırlatma',
    createdAt: Date.now(),
    updatedAt: Date.now(),
    isDefault: true,
  },
  
  // MOTIVATIONAL
  {
    id: 'motivational-fire',
    name: '🔥 Güç ve Enerji',
    description: 'Ateş emojili güç mesajı',
    jobs: [
      {
        id: 'txt',
        type: 'text',
        name: 'Mesaj',
        content: {
          text: '🔥 {{message}} 🔥',
          fontSize: 28,
          bold: true,
          align: 'center',
          marginTop: 15,
          marginBottom: 15,
        },
        createdAt: Date.now(),
        updatedAt: Date.now(),
        order: 0,
      },
    ],
    variables: [{ name: 'message', label: 'Güç Mesajın', type: 'text', defaultValue: 'Asla Pes Etme!', required: true }],
    category: 'Motivasyon',
    createdAt: Date.now(),
    updatedAt: Date.now(),
    isDefault: true,
  },
  {
    id: 'motivational-rocket',
    name: '🚀 Roket Fırlatma',
    description: 'Roket emojili başarı',
    jobs: [
      {
        id: 'txt',
        type: 'text',
        name: 'Mesaj',
        content: {
          text: '🚀 {{message}} 🚀',
          fontSize: 26,
          bold: true,
          align: 'center',
          marginTop: 12,
          marginBottom: 12,
        },
        createdAt: Date.now(),
        updatedAt: Date.now(),
        order: 0,
      },
    ],
    variables: [{ name: 'message', label: 'Başarı Mesajın', type: 'text', defaultValue: 'Hedefe Ulaştık!', required: false }],
    category: 'Motivasyon',
    createdAt: Date.now(),
    updatedAt: Date.now(),
    isDefault: true,
  },
];

export const TEMPLATE_CATEGORIES = [
  'Tümü',
  'Kawaii',
  'Emoji',
  'Hayvanlar',
  'Kutlama',
  'Teşekkür',
  'Hatırlatma',
  'Motivasyon',
];

export function getTemplatesByCategory(category: string): Template[] {
  if (category === 'Tümü') return DEFAULT_TEMPLATES;
  return DEFAULT_TEMPLATES.filter(t => t.category === category);
}

export function getTemplateById(id: string): Template | undefined {
  return DEFAULT_TEMPLATES.find(t => t.id === id);
}
