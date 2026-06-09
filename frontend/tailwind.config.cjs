/** @type {import('tailwindcss').Config} */
module.exports = {
  content: [
    './index.html',
    './src/**/*.{vue,ts,js}'
  ],
  theme: {
    extend: {
      colors: {
        primary: '#16428c',
        secondary: '#3b82f6',
        adminBlue: '#5b8cff',
        bgGray: '#f0f2f5',
        darkBlue: '#0b2046',
        brandBlue: '#2563eb'
      }
    }
  },
  safelist: [
    {
      pattern: /^(bg|text|border)-(slate|gray|blue|indigo|emerald|green|teal|cyan|orange|amber|yellow|red|rose|purple)-(50|100|200|300|400|500|600|700|800|900)(\/(10|20|30|40|50|60|70|80))?$/
    },
    {
      pattern: /^(bg|text|border)-(slate|gray|blue|indigo|emerald|green|teal|cyan|orange|amber|yellow|red|rose|purple)-(50|100|200|300|400|500|600|700)$/,
      variants: ['hover', 'focus']
    },
    {
      pattern: /^(grid|flex|hidden|block|inline-flex|items-center|justify-between|justify-center|rounded|rounded-md|rounded-lg|rounded-xl|shadow|shadow-sm|shadow-md|overflow-hidden|overflow-y-auto|overflow-x-auto)$/
    }
  ]
}
