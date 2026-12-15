let scriptLoadPromise = null
let cachedAppId = ''
let captchaInitPromise = null

function loadSdkScript(sdkUrl) {
  if (typeof window.initAlicom4 === 'function') {
    return Promise.resolve()
  }
  if (scriptLoadPromise) {
    return scriptLoadPromise
  }
  scriptLoadPromise = new Promise((resolve, reject) => {
    const script = document.createElement('script')
    script.type = 'text/javascript'
    script.charset = 'utf-8'
    script.src = sdkUrl || '/sdk/ct4.js'
    script.onload = () => {
      if (typeof window.initAlicom4 === 'function') {
        resolve()
      } else {
        scriptLoadPromise = null
        reject(new Error('图形认证 SDK 加载异常，请检查 ct4.js 文件'))
      }
    }
    script.onerror = () => {
      scriptLoadPromise = null
      reject(new Error('图形认证组件加载失败，请确认已放置 ct4.js'))
    }
    document.head.appendChild(script)
  })
  return scriptLoadPromise
}

function getCaptchaInstance(appId, sdkUrl) {
  if (captchaInitPromise && cachedAppId === appId) {
    return captchaInitPromise
  }
  cachedAppId = appId
  captchaInitPromise = loadSdkScript(sdkUrl).then(
    () =>
      new Promise((resolve, reject) => {
        window.initAlicom4(
          {
            captchaId: appId,
            product: 'bind'
          },
          (captchaObj) => {
            captchaObj.onReady(() => resolve(captchaObj))
            captchaObj.onError((err) => {
              captchaInitPromise = null
              reject(new Error(err?.msg || '图形认证初始化失败'))
            })
          }
        )
      })
  )
  return captchaInitPromise
}

/**
 * 弹出阿里云图形/滑块认证（product: bind），验证通过返回二次校验票据。
 */
export async function showPopupCaptcha(config) {
  if (!config?.appId) {
    throw new Error('图形认证 appId 未配置')
  }
  const captchaObj = await getCaptchaInstance(config.appId, config.sdkUrl)

  return new Promise((resolve, reject) => {
    let settled = false

    const handleSuccess = () => {
      if (settled) return
      settled = true
      const result = captchaObj.getValidate() || {}
      captchaObj.reset()
      resolve({
        lotNumber: result.lot_number,
        captchaOutput: result.captcha_output,
        passToken: result.pass_token,
        genTime: result.gen_time
      })
    }

    const handleClose = () => {
      if (settled) return
      settled = true
      const err = new Error('已取消图形验证')
      err.canceled = true
      reject(err)
    }

    const handleError = (err) => {
      if (settled) return
      settled = true
      reject(new Error(err?.msg || '图形验证异常，请重试'))
    }

    captchaObj.onSuccess(handleSuccess)
    if (typeof captchaObj.onClose === 'function') {
      captchaObj.onClose(handleClose)
    }
    captchaObj.onError(handleError)
    captchaObj.showCaptcha()
  })
}
