/** @type {import('tailwindcss').Config} */
export default {
  content: [
    './index.html',
    './src/**/*.{vue,js,ts,jsx,tsx}'
  ],
  theme: {
    extend: {
      colors: {
        ink: {
          0: '#090e0c',
          1: '#0e1512',
          2: '#141d19',
          3: '#1b2721',
          4: '#24342c'
        },
        paper: {
          DEFAULT: '#e9e1d0',
          hi: '#f3ecdf',
          lo: '#ddd3bf',
          ink: '#20261f',
          muted: '#58564a'
        },
        cinnabar: {
          DEFAULT: '#b23a2c',
          deep: '#87271d',
          bright: '#c84b38'
        },
        brass: {
          DEFAULT: '#b39458',
          bright: '#d8b878'
        },
        jade: {
          DEFAULT: '#7f9a89',
          deep: '#425d4f'
        },
        cream: '#f1e9db'
      },
      fontFamily: {
        display: ['"Noto Serif SC"', '"Source Han Serif SC"', '"Songti SC"', '"STSong"', '"SimSun"', 'Georgia', 'serif'],
        ui: ['"PingFang SC"', '"HarmonyOS Sans SC"', '"Microsoft YaHei"', '"Segoe UI"', 'system-ui', '-apple-system', 'sans-serif'],
        mono: ['"Cascadia Mono"', '"SFMono-Regular"', '"Consolas"', '"Liberation Mono"', 'monospace']
      }
    }
  },
  plugins: []
}
