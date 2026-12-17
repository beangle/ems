import { beforeEach, describe, expect, it } from 'vitest'
import { buildEmsLoginServiceUrl, clearEmsAuthQueryParams } from '../src/api/authNavigation'

const APP_BASE = '/qos/evaluation/'

describe('EMS 认证导航', () => {
  beforeEach(() => {
    window.history.replaceState(null, '', '/')
  })

  it('保留应用内深链和业务查询参数', () => {
    expect(
      buildEmsLoginServiceUrl('http://localhost:5173/qos/evaluation/setting/questionnaire', APP_BASE),
    ).toBe('http://localhost:5173/qos/evaluation/setting/questionnaire')
    expect(
      buildEmsLoginServiceUrl(
        'http://localhost:5173/qos/evaluation/admin/questionnaire-clazz?semester.id=423&questionnaireId=261',
        APP_BASE,
      ),
    ).toBe(
      'http://localhost:5173/qos/evaluation/admin/questionnaire-clazz?semester.id=423&questionnaireId=261',
    )
  })

  it('清理登录态参数但保留本地调试参数', () => {
    expect(
      buildEmsLoginServiceUrl(
        'http://localhost:5173/qos/evaluation/setting/questionnaire?URP_SID=sid-1&token=t&name=n&code=c&micro=1',
        APP_BASE,
      ),
    ).toBe('http://localhost:5173/qos/evaluation/setting/questionnaire?micro=1')
  })

  it('应用根路径补斜杠，非应用路径回退到应用根', () => {
    expect(buildEmsLoginServiceUrl('http://localhost:5173/qos/evaluation', APP_BASE)).toBe(
      'http://localhost:5173/qos/evaluation/',
    )
    expect(buildEmsLoginServiceUrl('http://localhost/portal#/index', APP_BASE)).toBe(
      'http://localhost/qos/evaluation/',
    )
  })

  it('清理当前地址中的认证参数，保留业务查询串与 hash', () => {
    window.history.replaceState(
      null,
      '',
      '/qos/evaluation/admin/course-stat/info?id=23547&URP_SID=sid-1&token=t&name=n&code=c&micro=1#detail',
    )

    clearEmsAuthQueryParams()

    expect(window.location.pathname).toBe('/qos/evaluation/admin/course-stat/info')
    expect(window.location.search).toBe('?id=23547&micro=1')
    expect(window.location.hash).toBe('#detail')
  })
})
