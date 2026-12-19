package com.slayerroute;

import java.lang.reflect.Field;

final class TestAccess
{
	static void set(Object target, String name, Object value)
	{
		for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass())
		{
			try
			{
				final Field f = c.getDeclaredField(name);
				f.setAccessible(true);
				f.set(target, value);
				return;
			}
			catch (NoSuchFieldException e)
			{
				// look in the superclass
			}
			catch (IllegalAccessException e)
			{
				throw new IllegalStateException(e);
			}
		}
		throw new IllegalArgumentException(name);
	}
}
